package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.mockito.ArgumentCaptor;

class CsvRoundTripPropertyTest {

  // Separator, quote, CR, LF, tab, semicolon, apostrophe and non-ASCII: the
  // characters a hand-written example tends not to reach.
  private static final String AWKWARD = "abcXYZ019 ,;\"'\n\r\téü漢€=+-@";

  private static final String TAG_CHARS = "abcxyz019 ,\"é-\\";

  @Provide
  Arbitrary<List<Transaction>> ledgers() {
    Arbitrary<String> text = Arbitraries.strings().withChars(AWKWARD).ofMaxLength(20);
    Arbitrary<String> payee = text.filter(name -> !name.isBlank());
    Arbitrary<Set<String>> tags =
        Arbitraries.strings()
            .withChars(TAG_CHARS)
            .ofMinLength(1)
            .ofMaxLength(8)
            .set()
            .ofMinSize(0)
            .ofMaxSize(3);
    Arbitrary<String> category =
        Arbitraries.strings()
            .withChars(AWKWARD)
            .ofMinLength(1)
            .ofMaxLength(12)
            .filter(name -> name.strip().equals(name))
            .injectNull(0.3);
    Arbitrary<Transaction> transaction =
        Combinators.combine(
                payee,
                Arbitraries.of(TransactionType.class),
                Arbitraries.bigDecimals()
                    .between(new BigDecimal("0.01"), new BigDecimal("1000000"))
                    .ofScale(2),
                Arbitraries.integers().between(0, 365 * 30).map(LocalDate.of(2000, 1, 1)::plusDays),
                text,
                tags,
                category)
            .as((name, type, amount, date, description, tagNames, categoryName) ->
                Transaction.builder()
                    .payee(name)
                    .type(type)
                    .category(categoryName == null ? null : Category.named(categoryName))
                    .amount(amount)
                    .date(date)
                    .memo(description)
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
    when(transactionService.list(any(), any())).thenReturn(originals);
    CSVImportExportService service =
        new CSVImportExportService(
            transactionService, Validation.buildDefaultValidatorFactory().getValidator());
    Account account = new Account("main");

    String csv = service.export(account, TransactionFilter.NONE, null, null, null, null);
    service.importCSV(account, csv, null, null, null);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<Transaction>> captor = ArgumentCaptor.forClass(List.class);
    verify(transactionService).addAll(eq(account), captor.capture());
    List<Transaction> imported = captor.getValue();
    assertThat(imported).hasSameSizeAs(originals);
    for (int i = 0; i < originals.size(); i++) {
      Transaction original = originals.get(i);
      Transaction copy = imported.get(i);
      assertThat(copy.getPayee()).isEqualTo(original.getPayee());
      assertThat(copy.getType()).isEqualTo(original.getType());
      assertThat(copy.getAmount()).isEqualTo(original.getAmount());
      assertThat(copy.getDate()).isEqualTo(original.getDate());
      assertThat(copy.getMemo()).isEqualTo(original.getMemo());
      assertThat(tagNames(copy)).isEqualTo(tagNames(original));
      assertThat(categoryName(copy)).isEqualTo(categoryName(original));
    }
  }

  private static String categoryName(Transaction transaction) {
    return transaction.getCategory() == null ? null : transaction.getCategory().getName();
  }

  private static Set<String> tagNames(Transaction transaction) {
    return transaction.getTags().stream().map(Tag::getName).collect(Collectors.toSet());
  }
}
