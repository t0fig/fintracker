package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

  @Mock private TemplateEngine templateEngine;
  @Mock private TransactionService transactionService;
  @Mock private CategoryService categoryService;

  private ReportService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new ReportService(templateEngine, transactionService, categoryService);
    account = new Account("main");
    when(templateEngine.process(eq("report.html"), any(Context.class)))
        .thenReturn("<html><body>report</body></html>");
  }

  private static Transaction transaction(
      String name, TransactionType type, double amount, LocalDate date, String... tagNames) {
    LinkedHashSet<Tag> tags = new LinkedHashSet<>();
    long id = 1;
    for (String tagName : tagNames) {
      Tag tag = new Tag(tagName);
      tag.setId(id++);
      tags.add(tag);
    }
    return Transaction.builder()
        .payee(name)
        .type(type)
        .amount(Money.money(amount))
        .date(date)
        .memo("")
        .tags(tags)
        .build();
  }

  private Context generate(
      List<Transaction> transactions,
      LocalDate start,
      LocalDate end,
      TransactionType type,
      List<String> tags,
      Double min,
      Double max) {
    when(transactionService.list(any(), any())).thenReturn(transactions);

    service.generateReport(
        account,
        TransactionFilter.of(
            start,
            end,
            type,
            null,
            tags,
            min == null ? null : BigDecimal.valueOf(min),
            max == null ? null : BigDecimal.valueOf(max),
            null));

    ArgumentCaptor<Context> captor = ArgumentCaptor.forClass(Context.class);
    verify(templateEngine).process(eq("report.html"), captor.capture());
    return captor.getValue();
  }

  private Context generate(List<Transaction> transactions) {
    return generate(transactions, null, null, null, null, null, null);
  }

  @Test
  void savedIsIncomeMinusSpending() {
    Context context =
        generate(
            List.of(
                transaction("salary", TransactionType.INCOME, 1000.0, LocalDate.of(2026, 1, 1)),
                transaction("rent", TransactionType.EXPENSE, 400.0, LocalDate.of(2026, 1, 2))));

    assertThat(context.getVariable("income")).isEqualTo(Money.money(1000));
    assertThat(context.getVariable("spending")).isEqualTo(Money.money(400));
    assertThat(context.getVariable("saved")).isEqualTo(Money.money(600));
  }

  @Test
  void transfersAreListedButLeftOutOfTheTotalsAndTheSpendingBreakdown() {
    Category transfers =
        new Category("Transfers", "Other", CategoryKind.TRANSFER, CategoryColor.BLUE, "x", 14);
    Transaction toSavings =
        transaction("to savings", TransactionType.EXPENSE, 500.0, LocalDate.of(2026, 1, 3));
    toSavings.setCategory(transfers);
    Context context =
        generate(
            List.of(
                transaction("salary", TransactionType.INCOME, 1000.0, LocalDate.of(2026, 1, 1)),
                transaction("rent", TransactionType.EXPENSE, 400.0, LocalDate.of(2026, 1, 2)),
                toSavings));

    assertThat(context.getVariable("spending")).isEqualTo(Money.money(400));
    assertThat(context.getVariable("saved")).isEqualTo(Money.money(600));
    assertThat(context.getVariable("spending_by_category"))
        .asInstanceOf(InstanceOfAssertFactories.LIST)
        .hasSize(1);
    assertThat(context.getVariable("transactions"))
        .asInstanceOf(InstanceOfAssertFactories.LIST)
        .hasSize(3);
  }

  @Test
  void totalsFollowTheFilteredListSoATypeFilterLeavesTheOtherSideAtZero() {
    Context context =
        generate(
            List.of(
                transaction("salary", TransactionType.INCOME, 1000.0, LocalDate.of(2026, 1, 1))),
            null,
            null,
            TransactionType.INCOME,
            null,
            null,
            null);

    assertThat(context.getVariable("income")).isEqualTo(Money.money(1000));
    assertThat(context.getVariable("spending")).isEqualTo(Money.money(0));
    assertThat(context.getVariable("saved")).isEqualTo(Money.money(1000));
  }

  @Test
  void anEmptyReportSaysNoneEverywhere() {
    Context context = generate(List.of());

    assertThat(context.getVariable("biggest_spending")).isEqualTo("none");
    assertThat(context.getVariable("days_by_amount")).isEqualTo("none");
    assertThat(context.getVariable("tags_by_amount")).isEqualTo("none");
    assertThat(context.getVariable("tags_by_frequency")).isEqualTo("none");
  }

  @Test
  void theTimePeriodReflectsTheSuppliedBounds() {
    assertThat(
            generate(
                    List.of(),
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 1, 31),
                    null,
                    null,
                    null,
                    null)
                .getVariable("time_period"))
        .isEqualTo("Jan 1, 2026 - Jan 31, 2026");
  }

  @Test
  void theTimePeriodIsAllTimeWithoutBounds() {
    assertThat(generate(List.of()).getVariable("time_period")).isEqualTo("all time");
  }

  @Test
  void theTimePeriodReportsOnlyAStart() {
    assertThat(
            generate(List.of(), LocalDate.of(2026, 1, 1), null, null, null, null, null)
                .getVariable("time_period"))
        .isEqualTo("since Jan 1, 2026");
  }

  @Test
  void theTimePeriodReportsOnlyAnEnd() {
    assertThat(
            generate(List.of(), null, LocalDate.of(2026, 1, 31), null, null, null, null)
                .getVariable("time_period"))
        .isEqualTo("until Jan 31, 2026");
  }

  @Test
  void theFilterSummaryReportsTypeTagsAndAmount() {
    Context context =
        generate(List.of(), null, null, TransactionType.INCOME, List.of("food", "work"), 5.0, 50.0);

    assertThat(context.getVariable("types")).isEqualTo("Income");
    assertThat(context.getVariable("categories")).isEqualTo("all");
    assertThat(context.getVariable("search")).isEqualTo("none");
    assertThat(context.getVariable("tags")).isEqualTo("food, work");
    assertThat(context.getVariable("amount")).isEqualTo("5.0 - 50.0");
  }

  @Test
  void theAmountSummaryIsNoneWithoutBounds() {
    assertThat(generate(List.of()).getVariable("amount")).isEqualTo("none");
  }

  @Test
  void theAmountSummaryReportsOnlyAMinimum() {
    assertThat(generate(List.of(), null, null, null, null, 5.0, null).getVariable("amount"))
        .isEqualTo(">= 5.0");
  }

  @Test
  void theAmountSummaryReportsOnlyAMaximum() {
    assertThat(generate(List.of(), null, null, null, null, null, 50.0).getVariable("amount"))
        .isEqualTo("<= 50.0");
  }

  @Test
  void daysAreRankedByTotalAmountDescending() {
    Context context =
        generate(
            List.of(
                transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
                transaction("b", TransactionType.EXPENSE, 5.0, LocalDate.of(2026, 1, 1)),
                transaction("c", TransactionType.EXPENSE, 100.0, LocalDate.of(2026, 1, 2))));

    assertThat(context.getVariable("days_by_amount"))
        .isEqualTo("Jan 2, 2026 (spent 100.00), Jan 1, 2026 (spent 15.00)");
  }

  @Test
  void incomeDoesNotCountAsSpendingOnADay() {
    Context context =
        generate(
            List.of(
                transaction("salary", TransactionType.INCOME, 2000.0, LocalDate.of(2026, 1, 1)),
                transaction("coffee", TransactionType.EXPENSE, 4.5, LocalDate.of(2026, 1, 1))));

    assertThat(context.getVariable("days_by_amount")).isEqualTo("Jan 1, 2026 (spent 4.50)");
  }

  @Test
  void tagsAreRankedByOccurrenceCount() {
    Context context =
        generate(
            List.of(
                transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food"),
                transaction("b", TransactionType.EXPENSE, 5.0, LocalDate.of(2026, 1, 2), "food"),
                transaction(
                    "c", TransactionType.EXPENSE, 20.0, LocalDate.of(2026, 1, 3), "travel")));

    assertThat(context.getVariable("tags_by_frequency"))
        .isEqualTo("food (2 times), travel (1 time)");
  }

  @Test
  void theTransactionTableFormatsDatesAndJoinsTags() {
    Context context =
        generate(
            List.of(
                transaction(
                    "coffee",
                    TransactionType.EXPENSE,
                    4.5,
                    LocalDate.of(2026, 3, 9),
                    "food",
                    "work")));

    assertThat(context.getVariable("transactions").toString())
        .contains("coffee")
        .contains("Mar 9, 2026")
        .contains("food, work");
  }

  @Test
  void theBiggestSpendingIgnoresIncome() {
    Context context =
        generate(
            List.of(
                transaction("salary", TransactionType.INCOME, 2000.0, LocalDate.of(2026, 1, 1)),
                transaction("rent", TransactionType.EXPENSE, 800.0, LocalDate.of(2026, 1, 2))));

    assertThat(context.getVariable("biggest_spending").toString()).startsWith("rent");
  }

  @Test
  void tagTotalsAreNotInflatedByRepeatedUse() {
    Context context =
        generate(
            List.of(
                transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food"),
                transaction("b", TransactionType.EXPENSE, 5.0, LocalDate.of(2026, 1, 2), "food")));

    assertThat(context.getVariable("tags_by_amount")).isEqualTo("food (spent 15.00)");
  }

  private static Transaction in(Transaction transaction, String category) {
    transaction.setCategory(
        new Category(
            category, "Food", CategoryKind.of(transaction.getType()), CategoryColor.AMBER, "x", 0));
    return transaction;
  }

  @Test
  void spendingIsBrokenDownByCategoryLargestFirstWithUncategorisedAsItsOwnLine() {
    Context context =
        generate(
            List.of(
                in(
                    transaction("rewe", TransactionType.EXPENSE, 30.0, LocalDate.of(2026, 1, 1)),
                    "Groceries"),
                in(
                    transaction("lidl", TransactionType.EXPENSE, 20.0, LocalDate.of(2026, 1, 2)),
                    "Groceries"),
                in(
                    transaction("flat", TransactionType.EXPENSE, 120.0, LocalDate.of(2026, 1, 3)),
                    "Rent"),
                transaction("kiosk", TransactionType.EXPENSE, 30.0, LocalDate.of(2026, 1, 4)),
                in(
                    transaction("salary", TransactionType.INCOME, 900.0, LocalDate.of(2026, 1, 1)),
                    "Salary")));

    assertThat(context.getVariable("spending_by_category"))
        .asInstanceOf(InstanceOfAssertFactories.list(ReportService.CategoryShare.class))
        .containsExactly(
            new ReportService.CategoryShare("Rent", Money.money(120), "60%"),
            new ReportService.CategoryShare("Groceries", Money.money(50), "25%"),
            new ReportService.CategoryShare("Uncategorized", Money.money(30), "15%"));
  }

  @Test
  void theFilterSummaryNamesTheChosenCategoriesAndTheSearch() {
    Category groceries =
        new Category("Groceries", "Food", CategoryKind.EXPENSE, CategoryColor.AMBER, "x", 0);
    groceries.setId(4L);
    Category rent =
        new Category("Rent", "Housing", CategoryKind.EXPENSE, CategoryColor.INDIGO, "x", 1);
    rent.setId(5L);
    when(categoryService.getAllByAccount(account)).thenReturn(List.of(groceries, rent));
    when(transactionService.list(any(), any())).thenReturn(List.of());

    service.generateReport(
        account,
        TransactionFilter.of(null, null, null, List.of("4", "none"), null, null, null, "rewe"));

    ArgumentCaptor<Context> captor = ArgumentCaptor.forClass(Context.class);
    verify(templateEngine).process(eq("report.html"), captor.capture());
    assertThat(captor.getValue().getVariable("categories")).isEqualTo("Groceries, Uncategorized");
    assertThat(captor.getValue().getVariable("search")).isEqualTo("rewe");
  }
}
