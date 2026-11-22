package me.t0fig.fintracker.query;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;

// Filtering runs in SQL, so its semantics are pinned against Postgres. Each
// test gets a fresh account; the differential test compares the query with a
// plain in-memory reference over random criteria.
class TransactionQueryIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();
  private static final int INCOME = Category.INCOME.getCategoryId();
  private static final int EXPENSE = Category.EXPENSE.getCategoryId();

  @Autowired private UserRepository userRepository;
  @Autowired private me.t0fig.fintracker.repository.AccountRepository accountRepository;
  @Autowired private TransactionService service;

  private org.springframework.transaction.support.TransactionTemplate transactions;
  private Account account;

  @Autowired
  void transactionTemplate(org.springframework.transaction.PlatformTransactionManager manager) {
    transactions = new org.springframework.transaction.support.TransactionTemplate(manager);
  }

  @BeforeEach
  void freshAccount() {
    String id = "query-" + SEQ.incrementAndGet();
    account = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
  }

  private Transaction add(
      String name, Category category, double amount, LocalDate date, String... tags) {
    Transaction transaction =
        Transaction.builder()
            .name(name)
            .category(category)
            .amount(money(amount))
            .date(date)
            .description("")
            .build();
    for (String tag : tags) {
      transaction.getTags().add(new Tag(tag));
    }
    Long accountId = account.getId();
    transactions.executeWithoutResult(
        status -> service.add(accountRepository.findById(accountId).orElseThrow(), transaction));
    return transaction;
  }

  private List<String> names(
      LocalDate start, LocalDate end, Integer category, List<String> tags, Double min, Double max) {
    return service
        .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            account,
            start,
            end,
            category,
            tags,
            min == null ? null : money(min),
            max == null ? null : money(max))
        .stream()
        .map(Transaction::getName)
        .toList();
  }

  @Test
  void noCriteriaReturnsEverythingNewestFirst() {
    add("oldest", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("newest", Category.INCOME, 10, LocalDate.of(2026, 3, 1));
    add("middle", Category.EXPENSE, 10, LocalDate.of(2026, 2, 1));

    assertThat(names(null, null, null, null, null, null))
        .containsExactly("newest", "middle", "oldest");
  }

  @Test
  void categorySelectsOneSide() {
    add("spend", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("earn", Category.INCOME, 20, LocalDate.of(2026, 1, 2));

    assertThat(names(null, null, INCOME, null, null, null)).containsExactly("earn");
  }

  @Test
  void anUnknownCategoryIdIsRejected() {
    assertThatThrownBy(() -> names(null, null, 7, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid categoryId");
  }

  @Test
  void dateBoundsAreInclusive() {
    add("before", Category.EXPENSE, 10, LocalDate.of(2026, 1, 9));
    add("start", Category.EXPENSE, 10, LocalDate.of(2026, 1, 10));
    add("end", Category.EXPENSE, 10, LocalDate.of(2026, 1, 20));
    add("after", Category.EXPENSE, 10, LocalDate.of(2026, 1, 21));

    assertThat(names(LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 20), null, null, null, null))
        .containsExactly("end", "start");
  }

  @Test
  void amountBoundsAreInclusive() {
    add("low", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("mid", Category.EXPENSE, 20, LocalDate.of(2026, 1, 2));
    add("high", Category.EXPENSE, 30, LocalDate.of(2026, 1, 3));

    assertThat(names(null, null, null, null, 10.0, 20.0)).containsExactlyInAnyOrder("low", "mid");
  }

  @Test
  void tagsRequireEveryRequestedTag() {
    add("both", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1), "food", "work");
    add("one", Category.EXPENSE, 10, LocalDate.of(2026, 1, 2), "food");
    add("none", Category.EXPENSE, 10, LocalDate.of(2026, 1, 3));

    assertThat(names(null, null, null, List.of("food", "work"), null, null))
        .containsExactly("both");
    assertThat(names(null, null, null, List.of("food"), null, null)).containsExactly("one", "both");
    assertThat(names(null, null, null, List.of(), null, null)).hasSize(3);
  }

  @Test
  void anotherAccountsTransactionsNeverMatch() {
    add("mine", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    Account mine = account;
    freshAccount();
    add("theirs", Category.EXPENSE, 10, LocalDate.of(2026, 1, 1));

    assertThat(
            service
                .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
                    mine, null, null, null, null, null, null)
                .stream()
                .map(Transaction::getName))
        .containsExactly("mine");
  }

  @Test
  void totalsAndBalanceAreExact() {
    add("a", Category.EXPENSE, 0.1, LocalDate.of(2026, 1, 1));
    add("b", Category.EXPENSE, 0.2, LocalDate.of(2026, 1, 2));
    add("c", Category.INCOME, 100, LocalDate.of(2026, 1, 3));

    assertThat(
            service.getSpendingByAccountDuringByTagsBetweenAmount(
                account, null, null, null, null, null))
        .isEqualTo(money("0.30"));
    assertThat(service.getBalanceOf(account)).isEqualTo(money("99.70"));
  }

  @Test
  void anEmptyAccountHasAZeroBalance() {
    assertThat(service.getBalanceOf(account)).isEqualTo(money(0));
  }

  @Test
  void pagesAreSlicesOfTheSameOrder() {
    for (int day = 1; day <= 7; day++) {
      add("d" + day, Category.EXPENSE, day, LocalDate.of(2026, 1, day));
    }

    Page<Transaction> first = service.getPage(account, null, null, null, null, null, null, 0, 3);
    Page<Transaction> last = service.getPage(account, null, null, null, null, null, null, 2, 3);

    assertThat(first.getTotalElements()).isEqualTo(7);
    assertThat(first.getContent())
        .extracting(Transaction::getName)
        .containsExactly("d7", "d6", "d5");
    assertThat(last.getContent()).extracting(Transaction::getName).containsExactly("d1");
  }

  @Test
  void anOversizedPageIsRejected() {
    assertThatThrownBy(
            () ->
                service.getPage(
                    account,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    0,
                    TransactionService.MAX_PAGE_SIZE + 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void theQueryAgreesWithAPlainReferenceOverRandomCriteria() {
    Random random = new Random(20261123);
    List<String> vocabulary = List.of("food", "work", "travel");
    List<Transaction> ledger = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      List<String> tags = vocabulary.stream().filter(tag -> random.nextInt(3) == 0).toList();
      ledger.add(
          add(
              "t" + i,
              random.nextBoolean() ? Category.INCOME : Category.EXPENSE,
              1 + random.nextInt(9999) / 100.0,
              LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365)),
              tags.toArray(String[]::new)));
    }

    for (int round = 0; round < 300; round++) {
      LocalDate start =
          random.nextBoolean() ? null : LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365));
      LocalDate end =
          random.nextBoolean() ? null : LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365));
      Integer category = random.nextBoolean() ? null : random.nextInt(2);
      List<String> tags =
          random.nextBoolean()
              ? null
              : vocabulary.stream().filter(tag -> random.nextInt(3) == 0).toList();
      BigDecimal min = random.nextBoolean() ? null : money(random.nextInt(10000) / 100.0);
      BigDecimal max = random.nextBoolean() ? null : money(random.nextInt(10000) / 100.0);

      List<String> expected =
          ledger.stream()
              .filter(t -> category == null || t.getCategory() == Category.fromId(category))
              .filter(t -> start == null || !t.getDate().isBefore(start))
              .filter(t -> end == null || !t.getDate().isAfter(end))
              .filter(t -> min == null || t.getAmount().compareTo(min) >= 0)
              .filter(t -> max == null || t.getAmount().compareTo(max) <= 0)
              .filter(
                  t ->
                      tags == null
                          || t.getTags().stream()
                              .map(Tag::getName)
                              .collect(Collectors.toSet())
                              .containsAll(tags))
              .sorted(
                  Comparator.comparing(Transaction::getDate)
                      .thenComparing(Transaction::getId)
                      .reversed())
              .map(Transaction::getName)
              .toList();

      List<String> actual =
          service
              .getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
                  account, start, end, category, tags, min, max)
              .stream()
              .map(Transaction::getName)
              .toList();

      assertThat(actual)
          .as(
              "round %d: %s..%s cat=%s tags=%s amount %s..%s",
              round, start, end, category, tags, min, max)
          .isEqualTo(expected);
    }
  }

  @Test
  void spendingWithFiltersEqualsTheSumOfTheFilteredExpenses() {
    add("a", Category.EXPENSE, 12.34, LocalDate.of(2026, 1, 1), "food");
    add("b", Category.EXPENSE, 0.66, LocalDate.of(2026, 1, 5), "food");
    add("c", Category.EXPENSE, 99, LocalDate.of(2026, 1, 9), "work");
    add("d", Category.INCOME, 50, LocalDate.of(2026, 1, 2), "food");

    assertThat(
            service.getSpendingByAccountDuringByTagsBetweenAmount(
                account, null, LocalDate.of(2026, 1, 6), List.of("food"), null, null))
        .isEqualTo(money("13.00"));
    assertThat(
            Set.of(
                service.getIncomeByAccountDuringByTagsBetweenAmount(
                    account, null, null, List.of("food"), null, null)))
        .containsExactly(money(50));
  }
}
