package me.t0fig.fintracker.query;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.Dashboard;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.dto.TransactionDTO;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.DashboardService;
import me.t0fig.fintracker.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// The dashboard is the separate totals endpoints in one query set; it must agree with them.
class DashboardIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();
  private static final LocalDate START = LocalDate.of(2026, 11, 1);
  private static final LocalDate END = LocalDate.of(2026, 11, 30);
  private static final LocalDate COMPARE_START = LocalDate.of(2026, 10, 1);
  private static final LocalDate COMPARE_END = LocalDate.of(2026, 10, 18);
  private static final String[] TAGS = {"work", "trip", "gift"};

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionService transactionService;
  @Autowired private DashboardService dashboardService;

  private TransactionTemplate transactions;
  private Account account;

  @Autowired
  void transactionTemplate(PlatformTransactionManager manager) {
    transactions = new TransactionTemplate(manager);
  }

  @BeforeEach
  void seededAccounts() {
    account = fresh();
    seed(account, new Random(7), 160);
    edgeRows(account);
    seed(fresh(), new Random(11), 40);
  }

  private void edgeRows(Account target) {
    Long transfers =
        target.getCategories().stream()
            .filter(c -> c.getName().equals("Transfers"))
            .findFirst()
            .orElseThrow()
            .getId();
    Long accountId = target.getId();
    transactions.executeWithoutResult(status -> {
      Account managed = accountRepository.findById(accountId).orElseThrow();
      for (LocalDate date : List.of(START.plusDays(3), COMPARE_START.plusDays(3), END)) {
        for (TransactionType type : TransactionType.values()) {
          transactionService.add(
              managed,
              Transaction.builder()
                  .payee("To savings")
                  .memo("")
                  .type(type)
                  .category(Category.reference(transfers))
                  .amount(money(1234.56))
                  .date(date)
                  .build());
        }
      }
    });
  }

  private Account fresh() {
    String id = "dashboard-" + SEQ.incrementAndGet();
    return userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
  }

  private void seed(Account target, Random random, int count) {
    List<Long> categories =
        new ArrayList<>(target.getCategories().stream().map(Category::getId).toList());
    categories.add(null);
    Long accountId = target.getId();
    transactions.executeWithoutResult(status -> {
      Account managed = accountRepository.findById(accountId).orElseThrow();
      for (int i = 0; i < count; i++) {
        Long category = categories.get(random.nextInt(categories.size()));
        TransactionType type =
            random.nextBoolean() ? TransactionType.INCOME : TransactionType.EXPENSE;
        if (category != null) {
          Category chosen =
              managed.getCategories().stream()
                  .filter(c -> c.getId().equals(category))
                  .findFirst()
                  .orElseThrow();
          if (!chosen.getKind().accepts(type)) {
            type =
                type == TransactionType.INCOME ? TransactionType.EXPENSE : TransactionType.INCOME;
          }
        }
        Transaction transaction =
            Transaction.builder()
                .payee("Payee " + random.nextInt(12))
                .memo("")
                .type(type)
                .category(category == null ? null : Category.reference(category))
                .amount(money(1 + random.nextInt(50_000) / 100.0))
                .date(LocalDate.of(2026, 5, 1).plusDays(random.nextInt(214)))
                .build();
        for (String tag : TAGS) {
          if (random.nextInt(4) == 0) {
            transaction.getTags().add(new Tag(tag));
          }
        }
        transactionService.add(managed, transaction);
      }
    });
  }

  private Dashboard dashboard() {
    return dashboardService.dashboard(account, START, END, COMPARE_START, COMPARE_END, 6);
  }

  @Test
  void theTotalsMatchTheSeparateQueries() {
    Dashboard dashboard = dashboard();

    assertThat(dashboard.balance()).isEqualTo(transactionService.balance(account));
    assertThat(dashboard.income())
        .isEqualTo(transactionService.income(account, TransactionFilter.between(START, END)));
    assertThat(dashboard.spending())
        .isEqualTo(transactionService.spending(account, TransactionFilter.between(START, END)));
    assertThat(dashboard.compareIncome())
        .isEqualTo(
            transactionService.income(
                account, TransactionFilter.between(COMPARE_START, COMPARE_END)));
    assertThat(dashboard.compareSpending())
        .isEqualTo(
            transactionService.spending(
                account, TransactionFilter.between(COMPARE_START, COMPARE_END)));
  }

  @Test
  void spendingByCategoryMatches() {
    assertThat(asMap(dashboard().spendingByCategory()))
        .isEqualTo(
            asMap(
                transactionService.spendingByCategory(
                    account, TransactionFilter.between(START, END))));
  }

  @Test
  void monthlyTotalsMatch() {
    assertThat(dashboard().monthlyTotals())
        .isEqualTo(transactionService.monthlyTotals(account, YearMonth.from(END), 6));
  }

  @Test
  void theUncategorisedCountMatchesTheUncategorisedFilter() {
    TransactionFilter uncategorised =
        TransactionFilter.of(null, null, null, List.of("none"), null, null, null, null);
    assertThat((long) dashboard().uncategorised())
        .isEqualTo(transactionService.page(account, uncategorised, 0, 1).getTotalElements());
  }

  @Test
  void recentTransactionsMatchTheFirstPageWithTheirTags() {
    List<TransactionDTO> expected =
        transactions.execute(status ->
            transactionService.page(account, TransactionFilter.NONE, 0, 5).stream()
                .map(Transaction::toDTO)
                .toList());
    List<TransactionDTO> actual = dashboard().recent().stream().map(Transaction::toDTO).toList();

    assertThat(actual)
        .extracting(TransactionDTO::id)
        .isEqualTo(expected.stream().map(TransactionDTO::id).toList());
    for (int i = 0; i < expected.size(); i++) {
      assertThat(new HashSet<>(actual.get(i).tags()))
          .isEqualTo(new HashSet<>(expected.get(i).tags()));
      assertThat(actual.get(i).amount()).isEqualTo(expected.get(i).amount());
      assertThat(actual.get(i).categoryId()).isEqualTo(expected.get(i).categoryId());
    }
  }

  @Test
  void anotherAccountsTransactionsNeverCount() {
    Account empty = fresh();

    Dashboard dashboard =
        dashboardService.dashboard(empty, START, END, COMPARE_START, COMPARE_END, 6);

    assertThat(dashboard.balance()).isZero();
    assertThat(dashboard.uncategorised()).isZero();
    assertThat(dashboard.recent()).isEmpty();
    assertThat(dashboard.spendingByCategory()).isEmpty();
  }

  private static Map<Long, java.math.BigDecimal> asMap(List<CategoryTotal> totals) {
    return totals.stream()
        .collect(
            Collectors.toMap(
                total -> total.categoryId() == null ? -1L : total.categoryId(),
                CategoryTotal::amount));
  }
}
