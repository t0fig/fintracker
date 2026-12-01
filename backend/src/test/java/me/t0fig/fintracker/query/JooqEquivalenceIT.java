package me.t0fig.fintracker.query;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.dto.TransactionDTO;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// Migration guard for D15 stage 1: the jOOQ reads must answer exactly as the Hibernate
// reads they replace, over random data and random filters. Removed with the Hibernate reads.
class JooqEquivalenceIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();
  private static final String[] PAYEES = {"Corner Deli", "corner deli", "Rent_1", "50% off", "Gym"};
  private static final String[] TAGS = {"work", "trip", "gift"};
  private static final String[] WORDS = {"deli", "ren", "%", "_", "o"};

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionService hibernate;
  @Autowired private TransactionQueries jooq;

  private TransactionTemplate transactions;
  private Account account;
  private List<Long> categoryIds;

  @Autowired
  void transactionTemplate(PlatformTransactionManager manager) {
    transactions = new TransactionTemplate(manager);
  }

  @BeforeEach
  void seeded() {
    account = fresh();
    categoryIds = account.getCategories().stream().map(Category::getId).toList();
    seed(account, new Random(3), 300);
    seed(fresh(), new Random(5), 60);
  }

  private Account fresh() {
    String id = "equivalence-" + SEQ.incrementAndGet();
    return userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
  }

  private void seed(Account target, Random random, int count) {
    Long accountId = target.getId();
    transactions.executeWithoutResult(status -> {
      Account managed = accountRepository.findById(accountId).orElseThrow();
      List<Category> categories = new ArrayList<>(managed.getCategories());
      categories.add(null);
      for (int i = 0; i < count; i++) {
        Category category = categories.get(random.nextInt(categories.size()));
        TransactionType type =
            random.nextBoolean() ? TransactionType.INCOME : TransactionType.EXPENSE;
        if (category != null && !category.getKind().accepts(type)) {
          type = type == TransactionType.INCOME ? TransactionType.EXPENSE : TransactionType.INCOME;
        }
        Transaction transaction =
            Transaction.builder()
                .payee(PAYEES[random.nextInt(PAYEES.length)])
                .memo(random.nextInt(3) == 0 ? "note " + WORDS[random.nextInt(WORDS.length)] : "")
                .type(type)
                .category(category == null ? null : Category.reference(category.getId()))
                .amount(money(1 + random.nextInt(30_000) / 100.0))
                .date(LocalDate.of(2026, 1, 1).plusDays(random.nextInt(334)))
                .build();
        for (String tag : TAGS) {
          if (random.nextInt(3) == 0) {
            transaction.getTags().add(new Tag(tag));
          }
        }
        hibernate.add(managed, transaction);
      }
    });
  }

  private TransactionFilter randomFilter(Random random) {
    LocalDate start = random.nextBoolean() ? LocalDate.of(2026, 1 + random.nextInt(11), 1) : null;
    LocalDate end = random.nextBoolean() ? LocalDate.of(2026, 1 + random.nextInt(11), 28) : null;
    TransactionType type =
        switch (random.nextInt(3)) {
          case 0 -> TransactionType.INCOME;
          case 1 -> TransactionType.EXPENSE;
          default -> null;
        };
    List<String> categories = new ArrayList<>();
    if (random.nextInt(3) == 0) {
      categories.add(String.valueOf(categoryIds.get(random.nextInt(categoryIds.size()))));
    }
    if (random.nextInt(4) == 0) {
      categories.add(TransactionFilter.UNCATEGORISED);
    }
    List<String> tags = random.nextInt(3) == 0 ? List.of(TAGS[random.nextInt(TAGS.length)]) : null;
    BigDecimal min = random.nextInt(4) == 0 ? money(random.nextInt(100)) : null;
    BigDecimal max = random.nextInt(4) == 0 ? money(100 + random.nextInt(200)) : null;
    String q = random.nextInt(3) == 0 ? WORDS[random.nextInt(WORDS.length)] : null;
    TransactionFilter filter =
        TransactionFilter.of(start, end, type, categories, tags, min, max, q);
    return random.nextInt(5) == 0 ? filter.withPayee("CORNER DELI") : filter;
  }

  @Test
  void listsPagesAndTotalsAgreeOverRandomFilters() {
    Random random = new Random(42);
    for (int round = 0; round < 200; round++) {
      TransactionFilter filter = randomFilter(random);
      String context = "filter " + filter;

      List<Long> expected =
          transactions.execute(
              status -> hibernate.list(account, filter).stream().map(Transaction::getId).toList());
      assertThat(jooq.list(account, filter).stream().map(Transaction::getId).toList())
          .as(context)
          .isEqualTo(expected);

      int size = 1 + random.nextInt(40);
      int page = random.nextInt(3);
      var hibernatePage =
          transactions.execute(status -> {
            var found = hibernate.page(account, filter, page, size);
            return Map.entry(
                found.getTotalElements(),
                found.getContent().stream().map(JooqEquivalenceIT::normal).toList());
          });
      var jooqPage = jooq.page(account, filter, page, size);
      assertThat(jooqPage.total()).as(context).isEqualTo(hibernatePage.getKey());
      assertThat(jooqPage.transactions().stream().map(JooqEquivalenceIT::normal).toList())
          .as(context)
          .isEqualTo(hibernatePage.getValue());

      assertThat(jooq.countedTotal(account, filter.withType(TransactionType.INCOME)))
          .as(context)
          .isEqualTo(hibernate.income(account, filter));
      assertThat(jooq.countedTotal(account, filter.withType(TransactionType.EXPENSE)))
          .as(context)
          .isEqualTo(hibernate.spending(account, filter));
      assertThat(asMap(jooq.spendingByCategory(account, filter)))
          .as(context)
          .isEqualTo(asMap(hibernate.spendingByCategory(account, filter)));
    }
  }

  @Test
  void balanceMonthlyTotalsAndPayeesAgree() {
    assertThat(jooq.balance(account)).isEqualTo(hibernate.balance(account));
    assertThat(jooq.monthlyTotals(account, YearMonth.of(2026, 11), 12))
        .isEqualTo(hibernate.monthlyTotals(account, YearMonth.of(2026, 11), 12));
    assertThat(jooq.latestPayees(account, TransactionService.MAX_PAYEES))
        .isEqualTo(hibernate.latestPayees(account));
  }

  private static TransactionDTO normal(Transaction transaction) {
    TransactionDTO dto = transaction.toDTO();
    return new TransactionDTO(
        dto.id(),
        dto.payee(),
        dto.memo(),
        dto.type(),
        dto.categoryId(),
        dto.amount(),
        dto.tags().stream().sorted().toList(),
        dto.date());
  }

  private static Map<Long, BigDecimal> asMap(List<CategoryTotal> totals) {
    return totals.stream()
        .collect(
            Collectors.toMap(
                total -> total.categoryId() == null ? -1L : total.categoryId(),
                CategoryTotal::amount));
  }
}
