package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Tables.CATEGORIES;
import static me.t0fig.fintracker.jooq.Tables.TAGS;
import static me.t0fig.fintracker.jooq.Tables.TAG_TRANSACTION;
import static me.t0fig.fintracker.jooq.Tables.TRANSACTIONS;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.falseCondition;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.row;
import static org.jooq.impl.DSL.rowNumber;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.trunc;
import static org.jooq.impl.DSL.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionCursor;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Record1;
import org.jooq.SelectField;
import org.jooq.SortField;
import org.springframework.stereotype.Repository;

@Repository
public class TransactionQueries {

  static final Condition COUNTED =
      CATEGORIES.ID.isNull().or(CATEGORIES.KIND.ne(CategoryKind.TRANSFER));
  static final Condition INCOME = TRANSACTIONS.TYPE.eq(TransactionType.INCOME);
  static final Condition EXPENSE = TRANSACTIONS.TYPE.eq(TransactionType.EXPENSE);
  static final SortField<?>[] NEWEST_FIRST = {TRANSACTIONS.DATE.desc(), TRANSACTIONS.ID.desc()};

  private static final char LIKE_ESCAPE = '\\';
  private static final Field<List<String>> TAG_NAMES =
      multiset(
              select(TAGS.NAME)
                  .from(TAG_TRANSACTION)
                  .join(TAGS)
                  .on(TAGS.ID.eq(TAG_TRANSACTION.TAG_ID))
                  .where(TAG_TRANSACTION.TRANSACTION_ID.eq(TRANSACTIONS.ID))
                  .orderBy(TAGS.NAME))
          .convertFrom(tags -> tags.map(Record1::value1));
  private static final List<SelectField<?>> ROW =
      List.of(
          TRANSACTIONS.ID,
          TRANSACTIONS.PAYEE,
          TRANSACTIONS.MEMO,
          TRANSACTIONS.TYPE,
          TRANSACTIONS.AMOUNT,
          TRANSACTIONS.DATE,
          CATEGORIES.ID,
          CATEGORIES.NAME,
          CATEGORIES.GROUP_NAME,
          CATEGORIES.KIND,
          CATEGORIES.COLOR,
          CATEGORIES.ICON,
          CATEGORIES.POSITION,
          TAG_NAMES);

  private final DSLContext db;

  public TransactionQueries(DSLContext db) {
    this.db = db;
  }

  public record Slice(List<Transaction> transactions, Long total, TransactionCursor next) {}

  public record PeriodTotals(
      BigDecimal balance,
      BigDecimal income,
      BigDecimal spending,
      BigDecimal compareIncome,
      BigDecimal compareSpending,
      int uncategorised) {}

  public PeriodTotals periodTotals(
      Account account,
      LocalDate start,
      LocalDate end,
      LocalDate compareStart,
      LocalDate compareEnd) {
    Condition period = TRANSACTIONS.DATE.between(start, end);
    Condition compared = TRANSACTIONS.DATE.between(compareStart, compareEnd);
    return db.select(
            sum(when(INCOME, TRANSACTIONS.AMOUNT).otherwise(TRANSACTIONS.AMOUNT.neg())),
            sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(INCOME).and(period)),
            sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(EXPENSE).and(period)),
            sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(INCOME).and(compared)),
            sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(EXPENSE).and(compared)),
            count().filterWhere(TRANSACTIONS.CATEGORY_ID.isNull()))
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .fetchSingle(record ->
            new PeriodTotals(
                scaled(record.value1()),
                scaled(record.value2()),
                scaled(record.value3()),
                scaled(record.value4()),
                scaled(record.value5()),
                record.value6()));
  }

  public Slice page(Account account, TransactionFilter filter, TransactionCursor after, int size) {
    Condition where = filtered(account, filter);
    Long total = after == null ? (long) db.fetchCount(TRANSACTIONS, where) : null;
    List<Transaction> rows =
        db.select(ROW)
            .from(TRANSACTIONS)
            .leftJoin(CATEGORIES)
            .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
            .where(where)
            .and(
                after == null
                    ? noCondition()
                    : row(TRANSACTIONS.DATE, TRANSACTIONS.ID).lt(after.date(), after.id()))
            .orderBy(NEWEST_FIRST)
            .limit(size + 1)
            .fetch(TransactionQueries::toTransaction);
    if (rows.size() <= size) {
      return new Slice(rows, total, null);
    }
    List<Transaction> page = List.copyOf(rows.subList(0, size));
    return new Slice(page, total, TransactionCursor.after(page.getLast()));
  }

  public List<Transaction> recent(Account account, int size) {
    return db.select(ROW)
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .orderBy(NEWEST_FIRST)
        .limit(size)
        .fetch(TransactionQueries::toTransaction);
  }

  public List<Transaction> list(Account account, TransactionFilter filter) {
    return db.select(ROW)
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(filtered(account, filter))
        .orderBy(NEWEST_FIRST)
        .fetch(TransactionQueries::toTransaction);
  }

  public Optional<Transaction> byId(Long id, Account account) {
    return byIds(account, List.of(id)).stream().findFirst();
  }

  public List<Transaction> byIds(Account account, Collection<Long> ids) {
    return db.select(ROW)
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .and(TRANSACTIONS.ID.in(ids))
        .fetch(TransactionQueries::toTransaction);
  }

  public Set<String> matchKeys(Long accountId, LocalDate from, LocalDate to) {
    return db.select(TRANSACTIONS.DATE, TRANSACTIONS.PAYEE, TRANSACTIONS.AMOUNT, TRANSACTIONS.TYPE)
        .from(TRANSACTIONS)
        .where(TRANSACTIONS.ACCOUNT_ID.eq(accountId))
        .and(TRANSACTIONS.DATE.between(from, to))
        .fetchSet(record ->
            Transaction.matchKey(
                record.value1(), record.value2(), record.value3(), record.value4()));
  }

  public Map<String, Long> learnedCategories(Account account, Collection<String> lowerCasePayees) {
    Field<String> payee = lower(TRANSACTIONS.PAYEE).as("payee");
    Field<Integer> rank =
        rowNumber()
            .over()
            .partitionBy(lower(TRANSACTIONS.PAYEE), TRANSACTIONS.TYPE)
            .orderBy(NEWEST_FIRST)
            .as("rank");
    var ranked =
        select(payee, TRANSACTIONS.TYPE, TRANSACTIONS.CATEGORY_ID, rank)
            .from(TRANSACTIONS)
            .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
            .and(TRANSACTIONS.CATEGORY_ID.isNotNull())
            .and(lower(TRANSACTIONS.PAYEE).in(lowerCasePayees))
            .asTable("ranked");
    return db.select(
            ranked.field(payee),
            ranked.field(TRANSACTIONS.TYPE),
            ranked.field(TRANSACTIONS.CATEGORY_ID))
        .from(ranked)
        .where(ranked.field(rank).eq(1))
        .fetchMap(record -> record.value1() + "|" + record.value2(), record -> record.value3());
  }

  public BigDecimal countedTotal(Account account, TransactionFilter filter) {
    return scaled(
        db.select(sum(TRANSACTIONS.AMOUNT))
            .from(TRANSACTIONS)
            .leftJoin(CATEGORIES)
            .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
            .where(filtered(account, filter))
            .and(COUNTED)
            .fetchSingle()
            .value1());
  }

  public BigDecimal balance(Account account) {
    return scaled(
        db.select(sum(when(INCOME, TRANSACTIONS.AMOUNT).otherwise(TRANSACTIONS.AMOUNT.neg())))
            .from(TRANSACTIONS)
            .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
            .fetchSingle()
            .value1());
  }

  public List<CategoryTotal> spendingByCategory(Account account, TransactionFilter filter) {
    Field<BigDecimal> total = sum(TRANSACTIONS.AMOUNT);
    return db.select(TRANSACTIONS.CATEGORY_ID, total)
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(filtered(account, filter.withType(TransactionType.EXPENSE)))
        .and(COUNTED)
        .groupBy(TRANSACTIONS.CATEGORY_ID)
        .orderBy(total.desc(), TRANSACTIONS.CATEGORY_ID.asc().nullsLast())
        .fetch(record -> new CategoryTotal(record.value1(), scaled(record.value2())));
  }

  public List<MonthTotal> monthlyTotals(Account account, YearMonth last, int months) {
    YearMonth first = last.minusMonths(months - 1L);
    Field<LocalDate> month = trunc(TRANSACTIONS.DATE, DatePart.MONTH);
    Map<YearMonth, MonthTotal> found =
        db
            .select(
                month,
                sum(TRANSACTIONS.AMOUNT).filterWhere(INCOME),
                sum(TRANSACTIONS.AMOUNT).filterWhere(EXPENSE))
            .from(TRANSACTIONS)
            .leftJoin(CATEGORIES)
            .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
            .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
            .and(COUNTED)
            .and(TRANSACTIONS.DATE.between(first.atDay(1), last.atEndOfMonth()))
            .groupBy(month)
            .fetch(record ->
                new MonthTotal(
                    YearMonth.from(record.value1()),
                    scaled(record.value2()),
                    scaled(record.value3())))
            .stream()
            .collect(Collectors.toMap(MonthTotal::month, total -> total));
    return Stream.iterate(first, each -> !each.isAfter(last), each -> each.plusMonths(1))
        .map(each -> found.getOrDefault(each, new MonthTotal(each, scaled(null), scaled(null))))
        .toList();
  }

  public List<Payee> latestPayees(Account account, int limit) {
    Field<Integer> rank =
        rowNumber()
            .over()
            .partitionBy(lower(TRANSACTIONS.PAYEE), TRANSACTIONS.TYPE)
            .orderBy(NEWEST_FIRST)
            .as("rank");
    var ranked =
        select(
                TRANSACTIONS.PAYEE,
                TRANSACTIONS.TYPE,
                TRANSACTIONS.CATEGORY_ID,
                TRANSACTIONS.DATE,
                TRANSACTIONS.ID,
                rank)
            .from(TRANSACTIONS)
            .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
            .asTable("ranked");
    return db.select(
            ranked.field(TRANSACTIONS.PAYEE),
            ranked.field(TRANSACTIONS.TYPE),
            ranked.field(TRANSACTIONS.CATEGORY_ID))
        .from(ranked)
        .where(ranked.field(rank).eq(1))
        .orderBy(ranked.field(TRANSACTIONS.DATE).desc(), ranked.field(TRANSACTIONS.ID).desc())
        .limit(limit)
        .fetch(record -> new Payee(record.value1(), record.value2(), record.value3()));
  }

  static Condition filtered(Account account, TransactionFilter filter) {
    List<Condition> conditions = new ArrayList<>();
    conditions.add(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()));
    if (filter.type() != null) {
      conditions.add(TRANSACTIONS.TYPE.eq(filter.type()));
    }
    if (filter.filtersCategories()) {
      conditions.add(
          (filter.categoryIds().isEmpty()
                  ? falseCondition()
                  : TRANSACTIONS.CATEGORY_ID.in(filter.categoryIds()))
              .or(filter.uncategorised() ? TRANSACTIONS.CATEGORY_ID.isNull() : falseCondition()));
    }
    if (filter.query() != null) {
      String pattern = "%" + escapeLike(filter.query().toLowerCase(Locale.ROOT)) + "%";
      conditions.add(
          lower(TRANSACTIONS.PAYEE)
              .like(pattern, LIKE_ESCAPE)
              .or(lower(TRANSACTIONS.MEMO).like(pattern, LIKE_ESCAPE)));
    }
    if (filter.payee() != null) {
      conditions.add(lower(TRANSACTIONS.PAYEE).eq(filter.payee().toLowerCase(Locale.ROOT)));
    }
    if (filter.start() != null) {
      conditions.add(TRANSACTIONS.DATE.ge(filter.start()));
    }
    if (filter.end() != null) {
      conditions.add(TRANSACTIONS.DATE.le(filter.end()));
    }
    if (filter.min() != null) {
      conditions.add(TRANSACTIONS.AMOUNT.ge(filter.min()));
    }
    if (filter.max() != null) {
      conditions.add(TRANSACTIONS.AMOUNT.le(filter.max()));
    }
    if (filter.tags() != null) {
      for (String tag : filter.tags()) {
        conditions.add(
            exists(
                selectOne()
                    .from(TAG_TRANSACTION)
                    .join(TAGS)
                    .on(TAGS.ID.eq(TAG_TRANSACTION.TAG_ID))
                    .where(TAG_TRANSACTION.TRANSACTION_ID.eq(TRANSACTIONS.ID))
                    .and(TAGS.NAME.eq(tag))));
      }
    }
    return conditions.stream().reduce(noCondition(), Condition::and);
  }

  static Transaction toTransaction(Record record) {
    return Transaction.builder()
        .id(record.get(TRANSACTIONS.ID))
        .payee(record.get(TRANSACTIONS.PAYEE))
        .memo(record.get(TRANSACTIONS.MEMO))
        .type(record.get(TRANSACTIONS.TYPE))
        .amount(record.get(TRANSACTIONS.AMOUNT))
        .date(record.get(TRANSACTIONS.DATE))
        .category(category(record))
        .tags(
            record.get(TAG_NAMES).stream()
                .map(Tag::new)
                .collect(Collectors.toCollection(LinkedHashSet::new)))
        .build();
  }

  static Category category(Record record) {
    Long categoryId = record.get(CATEGORIES.ID);
    if (categoryId == null) {
      return null;
    }
    Category category = Category.reference(categoryId);
    category.setName(record.get(CATEGORIES.NAME));
    category.setGroupName(record.get(CATEGORIES.GROUP_NAME));
    category.setKind(record.get(CATEGORIES.KIND));
    category.setColor(record.get(CATEGORIES.COLOR));
    category.setIcon(record.get(CATEGORIES.ICON));
    category.setPosition(record.get(CATEGORIES.POSITION));
    return category;
  }

  static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  static BigDecimal scaled(BigDecimal amount) {
    return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
  }
}
