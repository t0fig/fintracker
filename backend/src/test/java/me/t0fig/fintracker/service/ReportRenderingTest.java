package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.config.ThymeleafConfig;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;

// Renders the real report.html and PDF; only the data source is mocked.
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
            .payee("coffee")
            .type(TransactionType.EXPENSE)
            .amount(Money.money(4.5))
            .date(LocalDate.of(2026, 3, 9))
            .memo("")
            .tags(tags)
            .build();
    coffee.setId(1L);
    coffee.setCategory(
        new Category("Eating out", "Food", CategoryKind.EXPENSE, CategoryColor.ORANGE, "x", 6));
    Transaction salary =
        Transaction.builder()
            .payee("salary")
            .type(TransactionType.INCOME)
            .amount(Money.money(1000))
            .date(LocalDate.of(2026, 3, 1))
            .memo("<b>x</b> & \"y\" Gəncə Привет")
            .build();
    salary.setId(2L);

    TransactionService transactions = mock(TransactionService.class);
    when(transactions.list(any(), any())).thenReturn(List.of(coffee, salary));

    pdf =
        new ReportService(engine, transactions, mock(CategoryService.class))
            .generateReport(
                new Account("main"),
                TransactionFilter.of(
                    LocalDate.of(2026, 3, 1),
                    LocalDate.of(2026, 3, 31),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null));
  }

  @Test
  void theOutputIsAPdf() {
    assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
  }

  @Test
  void thePdfHoldsTheRowsAndTotals() throws Exception {
    String text = new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);

    assertThat(text)
        .contains("coffee")
        .contains("Eating out")
        .contains("995.50")
        .contains("Gəncə")
        .contains("Привет");
  }

  @Test
  void noAgplLibraryRendersTheReport() {
    assertThatThrownBy(() -> Class.forName("com.itextpdf.html2pdf.HtmlConverter"))
        .isInstanceOf(ClassNotFoundException.class);
  }

  @Test
  void theSummaryVariablesReachTheTemplate() {
    assertThat(html.get())
        .contains("Mar 1, 2026 - Mar 31, 2026")
        .contains(">1000.00<")
        .contains(">995.50<")
        .contains("coffee, Mar 9, 2026, 4.50");
  }

  @Test
  void userTextIsEscapedInTheReport() {
    assertThat(html.get())
        .contains("&lt;b&gt;x&lt;/b&gt; &amp; &quot;y&quot;")
        .doesNotContain("<b>x</b>");
  }

  @Test
  void eachTransactionRowIsRendered() {
    assertThat(html.get()).contains("coffee").contains("<td>Spending</td>").contains("food, work");
  }

  @Test
  void spendingByCategoryIsASectionOfItsOwn() {
    assertThat(html.get())
        .contains("Spending by category")
        .containsPattern("<td>Eating out</td>\\s*<td>4.50</td>\\s*<td>100%</td>");
  }

  @Test
  void noPlaceholderIsLeftUnrendered() {
    assertThat(html.get()).doesNotContain("${").doesNotContainPattern("\\sth:[a-z]+=");
  }
}
