package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReportServiceTest {

  @Mock private TemplateEngine templateEngine;
  @Mock private TransactionService transactionService;

  private ReportService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new ReportService(templateEngine, transactionService);
    account = new Account("main");
    when(templateEngine.process(eq("report.html"), any(Context.class)))
        .thenReturn("<html><body>report</body></html>");
  }

  private static Transaction transaction(
      String name, Category category, double amount, LocalDate date, String... tagNames) {
    LinkedHashSet<Tag> tags = new LinkedHashSet<>();
    long id = 1;
    for (String tagName : tagNames) {
      Tag tag = new Tag(tagName);
      tag.setId(id++);
      tags.add(tag);
    }
    return Transaction.builder()
        .name(name)
        .category(category)
        .amount(me.t0fig.fintracker.Money.money(amount))
        .date(date)
        .description("")
        .tags(tags)
        .build();
  }

  private Context generate(
      List<Transaction> transactions,
      double income,
      double spending,
      LocalDate start,
      LocalDate end,
      Integer category,
      List<String> tags,
      Double min,
      Double max) {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(transactions);
    when(transactionService.getIncomeByAccountDuringByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(income));
    when(transactionService.getSpendingByAccountDuringByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(spending));

    service.generateReport(
        account,
        start,
        end,
        category,
        tags,
        min == null ? null : java.math.BigDecimal.valueOf(min),
        max == null ? null : java.math.BigDecimal.valueOf(max));

    ArgumentCaptor<Context> captor = ArgumentCaptor.forClass(Context.class);
    verify(templateEngine).process(eq("report.html"), captor.capture());
    return captor.getValue();
  }

  private Context generate(List<Transaction> transactions, double income, double spending) {
    return generate(transactions, income, spending, null, null, null, null, null, null);
  }

  @Test
  void savedIsIncomeMinusSpending() {
    Context context = generate(List.of(), 1000.0, 400.0);

    assertThat(context.getVariable("income")).isEqualTo(me.t0fig.fintracker.Money.money(1000));
    assertThat(context.getVariable("spending")).isEqualTo(me.t0fig.fintracker.Money.money(400));
    assertThat(context.getVariable("saved")).isEqualTo(me.t0fig.fintracker.Money.money(600));
  }

  @Test
  void anEmptyReportSaysNoneEverywhere() {
    Context context = generate(List.of(), 0.0, 0.0);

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
                    0.0,
                    0.0,
                    LocalDate.of(2026, 1, 1),
                    LocalDate.of(2026, 1, 31),
                    null,
                    null,
                    null,
                    null)
                .getVariable("time_period"))
        .isEqualTo("01.01.2026 - 31.01.2026");
  }

  @Test
  void theTimePeriodIsAllTimeWithoutBounds() {
    assertThat(generate(List.of(), 0.0, 0.0).getVariable("time_period")).isEqualTo("all time");
  }

  @Test
  void theTimePeriodReportsOnlyAStart() {
    assertThat(
            generate(List.of(), 0.0, 0.0, LocalDate.of(2026, 1, 1), null, null, null, null, null)
                .getVariable("time_period"))
        .isEqualTo("since 01.01.2026");
  }

  @Test
  void theTimePeriodReportsOnlyAnEnd() {
    assertThat(
            generate(List.of(), 0.0, 0.0, null, LocalDate.of(2026, 1, 31), null, null, null, null)
                .getVariable("time_period"))
        .isEqualTo("until 31.01.2026");
  }

  @Test
  void theFilterSummaryReportsCategoryTagsAndAmount() {
    Context context =
        generate(
            List.of(),
            0.0,
            0.0,
            null,
            null,
            Category.INCOME.getCategoryId(),
            List.of("food", "work"),
            5.0,
            50.0);

    assertThat(context.getVariable("categories")).isEqualTo("INCOME");
    assertThat(context.getVariable("tags")).isEqualTo("food, work");
    assertThat(context.getVariable("amount")).isEqualTo("5.0 - 50.0");
  }

  @Test
  void theAmountSummaryIsNoneWithoutBounds() {
    assertThat(generate(List.of(), 0.0, 0.0).getVariable("amount")).isEqualTo("none");
  }

  @Test
  void theAmountSummaryReportsOnlyAMinimum() {
    assertThat(
            generate(List.of(), 0.0, 0.0, null, null, null, null, 5.0, null).getVariable("amount"))
        .isEqualTo(">= 5.0");
  }

  @Test
  void theAmountSummaryReportsOnlyAMaximum() {
    assertThat(
            generate(List.of(), 0.0, 0.0, null, null, null, null, null, 50.0).getVariable("amount"))
        .isEqualTo("<= 50.0");
  }

  @Test
  void daysAreRankedByTotalAmountDescending() {
    Context context =
        generate(
            List.of(
                transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
                transaction("b", Category.EXPENSE, 5.0, LocalDate.of(2026, 1, 1)),
                transaction("c", Category.EXPENSE, 100.0, LocalDate.of(2026, 1, 2))),
            0.0,
            115.0);

    assertThat(context.getVariable("days_by_amount"))
        .isEqualTo("02.01.2026 (spent 100.00), 01.01.2026 (spent 15.00)");
  }

  @Test
  void incomeDoesNotCountAsSpendingOnADay() {
    Context context =
        generate(
            List.of(
                transaction("salary", Category.INCOME, 2000.0, LocalDate.of(2026, 1, 1)),
                transaction("coffee", Category.EXPENSE, 4.5, LocalDate.of(2026, 1, 1))),
            2000.0,
            4.5);

    assertThat(context.getVariable("days_by_amount")).isEqualTo("01.01.2026 (spent 4.50)");
  }

  @Test
  void tagsAreRankedByOccurrenceCount() {
    Context context =
        generate(
            List.of(
                transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food"),
                transaction("b", Category.EXPENSE, 5.0, LocalDate.of(2026, 1, 2), "food"),
                transaction("c", Category.EXPENSE, 20.0, LocalDate.of(2026, 1, 3), "travel")),
            0.0,
            35.0);

    assertThat(context.getVariable("tags_by_frequency"))
        .isEqualTo("food (2 times), travel (1 times)");
  }

  @Test
  void theTransactionTableFormatsDatesAndJoinsTags() {
    Context context =
        generate(
            List.of(
                transaction(
                    "coffee", Category.EXPENSE, 4.5, LocalDate.of(2026, 3, 9), "food", "work")),
            0.0,
            4.5);

    assertThat(context.getVariable("transactions").toString())
        .contains("coffee")
        .contains("09.03.2026")
        .contains("food, work");
  }

  @Test
  void theBiggestSpendingIgnoresIncome() {
    Context context =
        generate(
            List.of(
                transaction("salary", Category.INCOME, 2000.0, LocalDate.of(2026, 1, 1)),
                transaction("rent", Category.EXPENSE, 800.0, LocalDate.of(2026, 1, 2))),
            2000.0,
            800.0);

    assertThat(context.getVariable("biggest_spending").toString()).startsWith("rent");
  }

  @Test
  void tagTotalsAreNotInflatedByRepeatedUse() {
    Context context =
        generate(
            List.of(
                transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food"),
                transaction("b", Category.EXPENSE, 5.0, LocalDate.of(2026, 1, 2), "food")),
            0.0,
            15.0);

    assertThat(context.getVariable("tags_by_amount")).isEqualTo("food (spent 15.00)");
  }
}
