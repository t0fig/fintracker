package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

class CsvRoundTripPropertyTest {

  // Separator, quote, CR, LF, tab, semicolon, apostrophe and non-ASCII: the
  // characters a hand-written example tends not to reach.
  private static final String AWKWARD = "abcXYZ019 ,;\"'\n\r\téü漢€";

  // Tags exclude '-' and are never empty: both are catalogued defects with
  // their own disabled tests in CSVImportExportServiceTest.
  private static final String TAG_CHARS = "abcxyz019 ,\"é";

  @Provide
  Arbitrary<List<Transaction>> ledgers() {
    Arbitrary<String> text = Arbitraries.strings().withChars(AWKWARD).ofMaxLength(20);
    Arbitrary<Set<String>> tags =
        Arbitraries.strings()
            .withChars(TAG_CHARS)
            .ofMinLength(1)
            .ofMaxLength(8)
            .set()
            .ofMinSize(1)
            .ofMaxSize(3);
    Arbitrary<Transaction> transaction =
        Combinators.combine(
                text,
                Arbitraries.of(Category.class),
                Arbitraries.bigDecimals()
                    .between(new java.math.BigDecimal("0.01"), new java.math.BigDecimal("1000000"))
                    .ofScale(2),
                Arbitraries.integers().between(0, 365 * 30).map(LocalDate.of(2000, 1, 1)::plusDays),
                text,
                tags)
            .as(
                (name, category, amount, date, description, tagNames) ->
                    Transaction.builder()
                        .name(name)
                        .category(category)
                        .amount(amount)
                        .date(date)
                        .description(description)
                        .tags(
                            tagNames.stream()
                                .map(Tag::new)
                                .collect(Collectors.toCollection(LinkedHashSet::new)))
                        .build());
    return transaction.list().ofMaxSize(5);
  }

  @Property(tries = 300)
  void exportThenImportPreservesEveryField(@ForAll("ledgers") List<Transaction> originals)
      throws Exception {
    TransactionService transactionService = mock(TransactionService.class);
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(originals);
    CSVImportExportService service = new CSVImportExportService(transactionService);
    Account account = new Account("main");

    String csv =
        service.export(account, null, null, null, null, null, null, null, null, null, null);
    service.importCSV(
        account,
        new MockMultipartFile("file", "x.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
        null,
        null,
        null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService, times(originals.size())).add(eq(account), captor.capture());
    List<Transaction> imported = captor.getAllValues();
    for (int i = 0; i < originals.size(); i++) {
      Transaction original = originals.get(i);
      Transaction copy = imported.get(i);
      assertThat(copy.getName()).isEqualTo(original.getName());
      assertThat(copy.getCategory()).isEqualTo(original.getCategory());
      assertThat(copy.getAmount()).isEqualTo(original.getAmount());
      assertThat(copy.getDate()).isEqualTo(original.getDate());
      assertThat(copy.getDescription()).isEqualTo(original.getDescription());
      assertThat(tagNames(copy)).isEqualTo(tagNames(original));
    }
  }

  private static Set<String> tagNames(Transaction transaction) {
    return transaction.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
  }
}
