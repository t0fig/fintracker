package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Tables.CATEGORIES;
import static me.t0fig.fintracker.jooq.Tables.TAGS;
import static me.t0fig.fintracker.jooq.Tables.TAG_TRANSACTION;
import static me.t0fig.fintracker.jooq.Tables.TRANSACTIONS;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.trunc;
import static org.jooq.impl.DSL.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.Record1;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardRepository {

  private static final Condition COUNTED =
      CATEGORIES.ID.isNull().or(CATEGORIES.KIND.ne(CategoryKind.TRANSFER));
  private static final Condition INCOME = TRANSACTIONS.TYPE.eq(TransactionType.INCOME);
  private static final Condition EXPENSE = TRANSACTIONS.TYPE.eq(TransactionType.EXPENSE);

  private final DSLContext db;

  public DashboardRepository(DSLContext db) {
    this.db = db;
  }

  public record Totals(
      BigDecimal balance,
      BigDecimal income,
      BigDecimal spending,
      BigDecimal compareIncome,
      BigDecimal compareSpending,
      int uncategorised) {}

  public Totals totals(
      Account account,
      LocalDate start,
      LocalDate end,
      LocalDate compareStart,
      LocalDate compareEnd) {
    Condition period = TRANSACTIONS.DATE.between(start, end);
    Condition compared = TRANSACTIONS.DATE.between(compareStart, compareEnd);
    return db.select(
            money(sum(when(INCOME, TRANSACTIONS.AMOUNT).otherwise(TRANSACTIONS.AMOUNT.neg()))),
            money(sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(INCOME).and(period))),
            money(sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(EXPENSE).and(period))),
            money(sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(INCOME).and(compared))),
            money(sum(TRANSACTIONS.AMOUNT).filterWhere(COUNTED.and(EXPENSE).and(compared))),
            count().filterWhere(TRANSACTIONS.CATEGORY_ID.isNull()))
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .fetchSingle(record ->
            new Totals(
                scaled(record.value1()),
                scaled(record.value2()),
                scaled(record.value3()),
                scaled(record.value4()),
                scaled(record.value5()),
                record.value6()));
  }

  public List<CategoryTotal> spendingByCategory(Account account, LocalDate start, LocalDate end) {
    Field<BigDecimal> total = sum(TRANSACTIONS.AMOUNT);
    return db.select(TRANSACTIONS.CATEGORY_ID, total)
        .from(TRANSACTIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .and(EXPENSE)
        .and(COUNTED)
        .and(TRANSACTIONS.DATE.between(start, end))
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

  public List<Transaction> recent(Account account, int limit) {
    return db.select(
            TRANSACTIONS.ID,
            TRANSACTIONS.PAYEE,
            TRANSACTIONS.MEMO,
            TRANSACTIONS.TYPE,
            TRANSACTIONS.CATEGORY_ID,
            TRANSACTIONS.AMOUNT,
            TRANSACTIONS.DATE,
            multiset(
                    select(TAGS.NAME)
                        .from(TAG_TRANSACTION)
                        .join(TAGS)
                        .on(TAGS.ID.eq(TAG_TRANSACTION.TAG_ID))
                        .where(TAG_TRANSACTION.TRANSACTION_ID.eq(TRANSACTIONS.ID))
                        .orderBy(TAGS.NAME))
                .convertFrom(tags -> tags.map(Record1::value1)))
        .from(TRANSACTIONS)
        .where(TRANSACTIONS.ACCOUNT_ID.eq(account.getId()))
        .orderBy(TRANSACTIONS.DATE.desc(), TRANSACTIONS.ID.desc())
        .limit(limit)
        .fetch(record ->
            Transaction.builder()
                .id(record.value1())
                .payee(record.value2())
                .memo(record.value3())
                .type(record.value4())
                .category(record.value5() == null ? null : Category.reference(record.value5()))
                .amount(record.value6())
                .date(record.value7())
                .tags(
                    record.value8().stream()
                        .map(Tag::new)
                        .collect(Collectors.toCollection(LinkedHashSet::new)))
                .build());
  }

  private static Field<BigDecimal> money(Field<BigDecimal> total) {
    return coalesce(total, inline(BigDecimal.ZERO));
  }

  private static BigDecimal scaled(BigDecimal amount) {
    return (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP);
  }
}
