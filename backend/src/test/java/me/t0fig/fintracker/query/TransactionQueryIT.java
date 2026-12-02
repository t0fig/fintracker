package me.t0fig.fintracker.query;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionCursor;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// Filtering runs in SQL, so its semantics are checked against Postgres.
class TransactionQueryIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionService service;

  private TransactionTemplate transactions;
  private Account account;
  private Map<String, Long> categoryIds;

  @Autowired
  void transactionTemplate(PlatformTransactionManager manager) {
    transactions = new TransactionTemplate(manager);
  }

  @BeforeEach
  void freshAccount() {
    String id = "query-" + SEQ.incrementAndGet();
    account = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
    categoryIds =
        account.getCategories().stream()
            .collect(Collectors.toMap(Category::getName, Category::getId));
  }

  private Transaction add(
      String name, TransactionType type, double amount, LocalDate date, String... tags) {
    return add(name, "", null, type, amount, date, tags);
  }

  private Transaction add(
      String name,
      String memo,
      String category,
      TransactionType type,
      double amount,
      LocalDate date,
      String... tags) {
    Transaction transaction =
        Transaction.builder()
            .payee(name)
            .memo(memo)
            .type(type)
            .category(category == null ? null : Category.reference(categoryIds.get(category)))
            .amount(money(amount))
            .date(date)
            .build();
    for (String tag : tags) {
      transaction.getTags().add(new Tag(tag));
    }
    Long accountId = account.getId();
    transactions.executeWithoutResult(
        status -> service.add(accountRepository.findById(accountId).orElseThrow(), transaction));
    return transaction;
  }

  private List<String> names(TransactionFilter filter) {
    return service.list(account, filter).stream().map(Transaction::getPayee).toList();
  }

  private static TransactionFilter filter(
      LocalDate start,
      LocalDate end,
      TransactionType type,
      List<String> tags,
      Double min,
      Double max) {
    return TransactionFilter.of(
        start,
        end,
        type,
        null,
        tags,
        min == null ? null : money(min),
        max == null ? null : money(max),
        null);
  }

  private static TransactionFilter byCategory(String... ids) {
    return TransactionFilter.of(null, null, null, List.of(ids), null, null, null, null);
  }

  private static TransactionFilter bySearch(String query) {
    return TransactionFilter.of(null, null, null, null, null, null, null, query);
  }

  @Test
  void noCriteriaReturnsEverythingNewestFirst() {
    add("oldest", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("newest", TransactionType.INCOME, 10, LocalDate.of(2026, 3, 1));
    add("middle", TransactionType.EXPENSE, 10, LocalDate.of(2026, 2, 1));

    assertThat(names(TransactionFilter.NONE)).containsExactly("newest", "middle", "oldest");
  }

  @Test
  void typeSelectsOneSide() {
    add("spend", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("earn", TransactionType.INCOME, 20, LocalDate.of(2026, 1, 2));

    assertThat(names(filter(null, null, TransactionType.INCOME, null, null, null)))
        .containsExactly("earn");
  }

  @Test
  void categoriesMatchAnyRequestedOneAndNoneMeansUncategorised() {
    LocalDate day = LocalDate.of(2026, 1, 1);
    add("rewe", "", "Groceries", TransactionType.EXPENSE, 10, day);
    add("landlord", "", "Rent", TransactionType.EXPENSE, 800, day.plusDays(1));
    add("kiosk", TransactionType.EXPENSE, 3, day.plusDays(2));

    String groceries = String.valueOf(categoryIds.get("Groceries"));
    String rent = String.valueOf(categoryIds.get("Rent"));
    assertThat(names(byCategory(groceries))).containsExactly("rewe");
    assertThat(names(byCategory(groceries, rent))).containsExactly("landlord", "rewe");
    assertThat(names(byCategory("none"))).containsExactly("kiosk");
    assertThat(names(byCategory("none", groceries))).containsExactly("kiosk", "rewe");
  }

  @Test
  void anotherAccountsCategoryIdMatchesNothing() {
    add("rewe", "", "Groceries", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    String mine = String.valueOf(categoryIds.get("Groceries"));
    freshAccount();

    assertThat(names(byCategory(mine))).isEmpty();
  }

  @Test
  void aNonNumericCategoryIdIsRejected() {
    assertThatThrownBy(() -> byCategory("food"))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Invalid category id food!");
  }

  @Test
  void searchMatchesPayeeOrMemoIgnoringCase() {
    LocalDate day = LocalDate.of(2026, 1, 1);
    add("REWE Markt", "", null, TransactionType.EXPENSE, 10, day);
    add("Kiosk", "bought rewe bags", null, TransactionType.EXPENSE, 1, day.plusDays(1));
    add("Rent", "", null, TransactionType.EXPENSE, 800, day.plusDays(2));

    assertThat(names(bySearch("rewe"))).containsExactly("Kiosk", "REWE Markt");
    assertThat(names(bySearch("  Markt "))).containsExactly("REWE Markt");
    assertThat(names(bySearch(" "))).hasSize(3);
  }

  @Test
  void searchTreatsWildcardsAsText() {
    LocalDate day = LocalDate.of(2026, 1, 1);
    add("100% refund", "", null, TransactionType.INCOME, 10, day);
    add("1000 refund", "", null, TransactionType.INCOME, 10, day.plusDays(1));
    add("a_b", "", null, TransactionType.INCOME, 10, day.plusDays(2));
    add("axb", "", null, TransactionType.INCOME, 10, day.plusDays(3));

    assertThat(names(bySearch("100%"))).containsExactly("100% refund");
    assertThat(names(bySearch("a_b"))).containsExactly("a_b");
  }

  @Test
  void dateBoundsAreInclusive() {
    add("before", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 9));
    add("start", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 10));
    add("end", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 20));
    add("after", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 21));

    assertThat(
            names(
                filter(
                    LocalDate.of(2026, 1, 10), LocalDate.of(2026, 1, 20), null, null, null, null)))
        .containsExactly("end", "start");
  }

  @Test
  void amountBoundsAreInclusive() {
    add("low", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("mid", TransactionType.EXPENSE, 20, LocalDate.of(2026, 1, 2));
    add("high", TransactionType.EXPENSE, 30, LocalDate.of(2026, 1, 3));

    assertThat(names(filter(null, null, null, null, 10.0, 20.0)))
        .containsExactlyInAnyOrder("low", "mid");
  }

  @Test
  void tagsRequireEveryRequestedTag() {
    add("both", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1), "food", "work");
    add("one", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 2), "food");
    add("none", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 3));

    assertThat(names(filter(null, null, null, List.of("food", "work"), null, null)))
        .containsExactly("both");
    assertThat(names(filter(null, null, null, List.of("food"), null, null)))
        .containsExactly("one", "both");
    assertThat(names(filter(null, null, null, List.of(), null, null))).hasSize(3);
  }

  @Test
  void anotherAccountsTransactionsNeverMatch() {
    add("mine", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    Account mine = account;
    freshAccount();
    add("theirs", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));

    assertThat(service.list(mine, TransactionFilter.NONE).stream().map(Transaction::getPayee))
        .containsExactly("mine");
  }

  @Test
  void totalsAndBalanceAreExact() {
    add("a", TransactionType.EXPENSE, 0.1, LocalDate.of(2026, 1, 1));
    add("b", TransactionType.EXPENSE, 0.2, LocalDate.of(2026, 1, 2));
    add("c", TransactionType.INCOME, 100, LocalDate.of(2026, 1, 3));

    assertThat(service.spending(account, TransactionFilter.NONE)).isEqualTo(money("0.30"));
    assertThat(service.balance(account)).isEqualTo(money("99.70"));
  }

  @Test
  void anEmptyAccountHasAZeroBalance() {
    assertThat(service.balance(account)).isEqualTo(money(0));
  }

  @Test
  void walkingEveryPageReturnsEachRowOnceInOrderAcrossManyRowsOnOneDate() {
    LocalDate busy = LocalDate.of(2026, 5, 10);
    for (int i = 0; i < 11; i++) {
      add("busy" + i, i % 2 == 0 ? TransactionType.EXPENSE : TransactionType.INCOME, 1 + i, busy);
    }
    for (int day = 1; day <= 6; day++) {
      add("before" + day, TransactionType.EXPENSE, day, busy.minusDays(day));
      add("after" + day, TransactionType.INCOME, day, busy.plusDays(day));
    }
    Account mine = account;
    freshAccount();
    add("theirs", TransactionType.EXPENSE, 1, busy);
    account = mine;
    TransactionFilter expenses = filter(null, null, TransactionType.EXPENSE, null, null, null);

    List<TransactionQueries.Slice> pages = walk(TransactionFilter.NONE, 4, () -> {});

    assertThat(pages).hasSize(6);
    assertThat(pages.getFirst().total()).isEqualTo(23);
    assertThat(pages.subList(1, 6)).allSatisfy(page -> assertThat(page.total()).isNull());
    assertThat(idsOf(pages)).doesNotHaveDuplicates().isEqualTo(ids(TransactionFilter.NONE));
    assertThat(idsOf(walk(expenses, 3, () -> {}))).hasSize(12).isEqualTo(ids(expenses));
    assertThat(service.page(account, TransactionFilter.NONE, null, 23).next()).isNull();
    assertThat(service.page(account, TransactionFilter.NONE, null, 22).next()).isNotNull();
  }

  @Test
  void aRowAddedMidWalkNeitherRepeatsNorSkipsTheOlderRows() {
    LocalDate day = LocalDate.of(2026, 5, 10);
    for (int i = 0; i < 10; i++) {
      add("t" + i, TransactionType.EXPENSE, 1 + i, day.minusDays(i / 3));
    }
    List<Long> before = ids(TransactionFilter.NONE);

    List<TransactionQueries.Slice> pages =
        walk(
            TransactionFilter.NONE,
            4,
            () -> {
              add("newest", TransactionType.EXPENSE, 1, day.plusDays(1));
              add("late on the cursor's day", TransactionType.EXPENSE, 1, day.minusDays(1));
            });

    assertThat(idsOf(pages)).isEqualTo(before);
  }

  private List<TransactionQueries.Slice> walk(
      TransactionFilter filter, int size, Runnable afterFirstPage) {
    List<TransactionQueries.Slice> pages = new ArrayList<>();
    TransactionCursor after = null;
    do {
      TransactionQueries.Slice page = service.page(account, filter, after, size);
      assertThat(page.transactions()).hasSizeLessThanOrEqualTo(size);
      pages.add(page);
      if (pages.size() == 1) {
        afterFirstPage.run();
      }
      after = page.next();
    } while (after != null && pages.size() < 100);
    return pages;
  }

  private static List<Long> idsOf(List<TransactionQueries.Slice> pages) {
    return pages.stream()
        .flatMap(page -> page.transactions().stream())
        .map(Transaction::getId)
        .toList();
  }

  private List<Long> ids(TransactionFilter filter) {
    return service.list(account, filter).stream().map(Transaction::getId).toList();
  }

  @Test
  void anOversizedPageIsRejected() {
    assertThatThrownBy(() ->
            service.page(
                account, TransactionFilter.NONE, null, TransactionService.MAX_PAGE_SIZE + 1))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void theQueryAgreesWithAPlainReferenceOverRandomCriteria() {
    Random random = new Random(20261123);
    List<String> vocabulary = List.of("food", "work", "travel");
    List<String> incomeCategories = new ArrayList<>(List.of("Salary"));
    List<String> expenseCategories = new ArrayList<>(List.of("Groceries", "Rent"));
    incomeCategories.add(null);
    expenseCategories.add(null);
    List<Transaction> ledger = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      List<String> tags = vocabulary.stream().filter(tag -> random.nextInt(3) == 0).toList();
      TransactionType type =
          random.nextBoolean() ? TransactionType.INCOME : TransactionType.EXPENSE;
      List<String> choices = type == TransactionType.INCOME ? incomeCategories : expenseCategories;
      ledger.add(
          add(
              "T" + i,
              "memo " + (i % 5),
              choices.get(random.nextInt(choices.size())),
              type,
              1 + random.nextInt(9999) / 100.0,
              LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365)),
              tags.toArray(String[]::new)));
    }
    List<String> categoryChoices =
        List.of(
            String.valueOf(categoryIds.get("Salary")),
            String.valueOf(categoryIds.get("Groceries")),
            String.valueOf(categoryIds.get("Rent")),
            "none");
    List<String> queries = List.of("t1", "T2", "MEMO 3", "emo");

    for (int round = 0; round < 300; round++) {
      LocalDate start =
          random.nextBoolean() ? null : LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365));
      LocalDate end =
          random.nextBoolean() ? null : LocalDate.of(2026, 1, 1).plusDays(random.nextInt(365));
      TransactionType type =
          random.nextBoolean() ? null : TransactionType.values()[random.nextInt(2)];
      List<String> categories =
          random.nextBoolean()
              ? null
              : categoryChoices.stream().filter(c -> random.nextInt(2) == 0).toList();
      List<String> tags =
          random.nextBoolean()
              ? null
              : vocabulary.stream().filter(tag -> random.nextInt(3) == 0).toList();
      BigDecimal min = random.nextBoolean() ? null : money(random.nextInt(10000) / 100.0);
      BigDecimal max = random.nextBoolean() ? null : money(random.nextInt(10000) / 100.0);
      String query = random.nextInt(3) == 0 ? queries.get(random.nextInt(queries.size())) : null;

      List<String> expected =
          ledger.stream()
              .filter(t -> type == null || t.getType() == type)
              .filter(t ->
                  categories == null
                      || categories.isEmpty()
                      || categories.contains(
                          t.getCategory() == null
                              ? "none"
                              : String.valueOf(t.getCategory().getId())))
              .filter(t -> start == null || !t.getDate().isBefore(start))
              .filter(t -> end == null || !t.getDate().isAfter(end))
              .filter(t -> min == null || t.getAmount().compareTo(min) >= 0)
              .filter(t -> max == null || t.getAmount().compareTo(max) <= 0)
              .filter(t ->
                  tags == null
                      || t.getTags().stream()
                          .map(Tag::getName)
                          .collect(Collectors.toSet())
                          .containsAll(tags))
              .filter(t ->
                  query == null
                      || (t.getPayee() + "\n" + t.getMemo())
                          .toLowerCase(Locale.ROOT)
                          .contains(query.toLowerCase(Locale.ROOT)))
              .sorted(
                  Comparator.comparing(Transaction::getDate)
                      .thenComparing(Transaction::getId)
                      .reversed())
              .map(Transaction::getPayee)
              .toList();

      List<String> actual =
          names(TransactionFilter.of(start, end, type, categories, tags, min, max, query));

      assertThat(actual)
          .as(
              "round %d: %s..%s type=%s categories=%s tags=%s amount %s..%s q=%s",
              round, start, end, type, categories, tags, min, max, query)
          .isEqualTo(expected);
    }
  }

  @Test
  void spendingByCategoryGroupsExpensesLargestFirstWithUncategorisedAsARow() {
    LocalDate day = LocalDate.of(2026, 11, 3);
    add("rewe", "", "Groceries", TransactionType.EXPENSE, 30, day);
    add("lidl", "", "Groceries", TransactionType.EXPENSE, 20.5, day);
    add("landlord", "", "Rent", TransactionType.EXPENSE, 800, day);
    add("kiosk", TransactionType.EXPENSE, 2, day);
    add("salary", "", "Salary", TransactionType.INCOME, 3000, day);
    add("old", "", "Rent", TransactionType.EXPENSE, 800, day.minusMonths(1));
    Account mine = account;
    Long rent = categoryIds.get("Rent");
    Long groceries = categoryIds.get("Groceries");
    freshAccount();
    add("theirs", "", "Groceries", TransactionType.EXPENSE, 999, day);

    assertThat(
            service.spendingByCategory(
                mine,
                TransactionFilter.of(
                    LocalDate.of(2026, 11, 1),
                    LocalDate.of(2026, 11, 30),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null)))
        .extracting(CategoryTotal::categoryId, CategoryTotal::amount)
        .containsExactly(
            tuple(rent, money(800)), tuple(groceries, money("50.50")), tuple(null, money(2)));
  }

  @Test
  void monthlyTotalsCoverEachMonthToTheLastInclusive() {
    add("jan rent", TransactionType.EXPENSE, 800, LocalDate.of(2026, 1, 31));
    add("feb salary", TransactionType.INCOME, 3000, LocalDate.of(2026, 2, 1));
    add("feb rent", TransactionType.EXPENSE, 800, LocalDate.of(2026, 2, 28));
    add("mar coffee", TransactionType.EXPENSE, 3, LocalDate.of(2026, 3, 1));

    assertThat(service.monthlyTotals(account, YearMonth.of(2026, 2), 2))
        .containsExactly(
            new MonthTotal(YearMonth.of(2026, 1), money(0), money(800)),
            new MonthTotal(YearMonth.of(2026, 2), money(3000), money(800)));
  }

  @Test
  void transfersMoveTheBalanceButStayOutOfIncomeSpendingAndMonthlyTotals() {
    LocalDate day = LocalDate.of(2026, 11, 3);
    add("salary", "", "Salary", TransactionType.INCOME, 3000, day);
    add("rewe", "", "Groceries", TransactionType.EXPENSE, 30, day);
    add("from savings", "", "Transfers", TransactionType.INCOME, 200, day);
    add("to savings", "", "Transfers", TransactionType.EXPENSE, 500, day);
    add("kiosk", TransactionType.EXPENSE, 2, day);
    TransactionFilter november =
        TransactionFilter.of(
            LocalDate.of(2026, 11, 1),
            LocalDate.of(2026, 11, 30),
            null,
            null,
            null,
            null,
            null,
            null);

    assertThat(service.income(account, november)).isEqualTo(money(3000));
    assertThat(service.spending(account, november)).isEqualTo(money(32));
    assertThat(service.spendingByCategory(account, november))
        .extracting(CategoryTotal::amount)
        .containsExactly(money(30), money(2));
    assertThat(service.monthlyTotals(account, YearMonth.of(2026, 11), 1))
        .containsExactly(new MonthTotal(YearMonth.of(2026, 11), money(3000), money(32)));
    assertThat(service.balance(account)).isEqualTo(money(2668));
  }

  @Test
  void categorisingSetsOrClearsTheCategoryOfEveryGivenTransaction() {
    LocalDate day = LocalDate.of(2026, 11, 3);
    Long a = add("uber", TransactionType.EXPENSE, 10, day).getId();
    Long b = add("UBER", TransactionType.EXPENSE, 12, day).getId();
    add("lidl", TransactionType.EXPENSE, 5, day);

    service.categorise(account, List.of(a, b), categoryIds.get("Public transport"));

    assertThat(names(byCategory(String.valueOf(categoryIds.get("Public transport")))))
        .containsExactlyInAnyOrder("uber", "UBER");
    service.categorise(account, List.of(a), null);
    assertThat(names(byCategory("none"))).containsExactlyInAnyOrder("uber", "lidl");
  }

  @Test
  void categorisingIsAllOrNothing() {
    LocalDate day = LocalDate.of(2026, 11, 3);
    Long expense = add("uber", TransactionType.EXPENSE, 10, day).getId();
    Long income = add("refund", TransactionType.INCOME, 10, day).getId();
    Account mine = account;
    Long groceries = categoryIds.get("Groceries");
    freshAccount();
    Long theirs = add("theirs", TransactionType.EXPENSE, 1, day).getId();
    Long theirCategory = categoryIds.get("Groceries");

    assertThatThrownBy(() -> service.categorise(mine, List.of(expense, theirs), groceries))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Transaction with id %d not found!", theirs);
    assertThatThrownBy(() -> service.categorise(mine, List.of(expense, income), groceries))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category Groceries is for expense transactions!");
    assertThatThrownBy(() -> service.categorise(mine, List.of(expense), theirCategory))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category with id %d not found!", theirCategory);
    account = mine;
    assertThat(names(byCategory("none"))).containsExactlyInAnyOrder("uber", "refund");
  }

  @Test
  void thePayeeFilterMatchesTheWholeNameInAnyCase() {
    LocalDate day = LocalDate.of(2026, 11, 3);
    add("Uber Trip", TransactionType.EXPENSE, 10, day);
    add("UBER TRIP", TransactionType.EXPENSE, 10, day);
    add("Uber Trip Help", TransactionType.EXPENSE, 10, day);

    assertThat(names(TransactionFilter.NONE.withPayee("uber trip")))
        .containsExactlyInAnyOrder("Uber Trip", "UBER TRIP");
  }

  @Test
  void latestPayeesKeepTheNewestRowPerPayeeAndTypeNewestFirst() {
    add("rewe", "", "Groceries", TransactionType.EXPENSE, 10, LocalDate.of(2026, 1, 1));
    add("REWE", "", "Eating out", TransactionType.EXPENSE, 10, LocalDate.of(2026, 2, 1));
    add("rewe", "", null, TransactionType.INCOME, 3, LocalDate.of(2026, 1, 15));
    add("landlord", "", "Rent", TransactionType.EXPENSE, 800, LocalDate.of(2026, 1, 20));
    Account mine = account;
    Long eatingOut = categoryIds.get("Eating out");
    Long rent = categoryIds.get("Rent");
    freshAccount();
    add("theirs", TransactionType.EXPENSE, 1, LocalDate.of(2026, 3, 1));

    assertThat(service.latestPayees(mine))
        .containsExactly(
            new Payee("REWE", TransactionType.EXPENSE, eatingOut),
            new Payee("landlord", TransactionType.EXPENSE, rent),
            new Payee("rewe", TransactionType.INCOME, null));
  }

  @Test
  void spendingWithFiltersEqualsTheSumOfTheFilteredExpenses() {
    add("a", TransactionType.EXPENSE, 12.34, LocalDate.of(2026, 1, 1), "food");
    add("b", TransactionType.EXPENSE, 0.66, LocalDate.of(2026, 1, 5), "food");
    add("c", TransactionType.EXPENSE, 99, LocalDate.of(2026, 1, 9), "work");
    add("d", TransactionType.INCOME, 50, LocalDate.of(2026, 1, 2), "food");

    assertThat(
            service.spending(
                account, filter(null, LocalDate.of(2026, 1, 6), null, List.of("food"), null, null)))
        .isEqualTo(money("13.00"));
    assertThat(
            Set.of(service.income(account, filter(null, null, null, List.of("food"), null, null))))
        .containsExactly(money(50));
  }
}
