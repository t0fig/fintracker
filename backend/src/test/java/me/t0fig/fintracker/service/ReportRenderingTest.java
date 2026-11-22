package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import me.t0fig.fintracker.config.ThymeleafConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;

// Renders the real report.html and the real PDF, with only the data source
// mocked. ReportServiceTest covers the aggregation with a mocked template.
class ReportRenderingTest {

  private final AtomicReference<String> html = new AtomicReference<>();
  private byte[] pdf;

  @BeforeEach
  void render() {
    TemplateEngine engine = spy(new ThymeleafConfig().templateEngine());
    doAnswer(
            invocation -> {
              String rendered = (String) invocation.callRealMethod();
              html.set(rendered);
              return rendered;
            })
        .when(engine)
        .process(eq("report.html"), any(IContext.class));

    LinkedHashSet<Tag> tags = new LinkedHashSet<>(List.of(new Tag("food"), new Tag("work")));
    Transaction coffee =
        Transaction.builder()
            .name("coffee")
            .category(Category.EXPENSE)
            .amount(me.t0fig.fintracker.Money.money(4.5))
            .date(LocalDate.of(2026, 3, 9))
            .description("")
            .tags(tags)
            .build();
    coffee.setId(1L);

    TransactionService transactions = mock(TransactionService.class);
    when(transactions.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(List.of(coffee));
    when(transactions.getIncomeByAccountDuringByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(1000));
    when(transactions.getSpendingByAccountDuringByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any()))
        .thenReturn(me.t0fig.fintracker.Money.money(4.5));

    pdf =
        new ReportService(engine, transactions)
            .generateReport(
                new Account("main"),
                LocalDate.of(2026, 3, 1),
                LocalDate.of(2026, 3, 31),
                null,
                null,
                null,
                null)
            .toByteArray();
  }

  @Test
  void theOutputIsAPdf() {
    assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
  }

  @Test
  void theSummaryVariablesReachTheTemplate() {
    assertThat(html.get())
        .contains("01.03.2026 - 31.03.2026")
        .contains("1000.0")
        .contains("995.5")
        .contains("coffee, 09.03.2026, 4.5");
  }

  @Test
  void theRenderedValuesAreNotTheTemplateFallbacks() {
    assertThat(html.get()).doesNotContain(">period<").doesNotContain(">categories<");
  }

  @Test
  void eachTransactionRowIsRendered() {
    assertThat(html.get()).contains("coffee").contains("EXPENSE").contains("food, work");
  }

  @Test
  void noPlaceholderIsLeftUnrendered() {
    assertThat(html.get()).doesNotContain("${").doesNotContainPattern("\\sth:[a-z]+=");
  }
}
