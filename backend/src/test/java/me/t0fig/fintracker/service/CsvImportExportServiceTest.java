package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.Validation;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.exception.WrongFilePasswordException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.utility.CryptoUtilAesGcm;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CsvImportExportServiceTest {

  private static final String PASSWORD = "correct horse battery staple";
  private static final LocalDate DATE = LocalDate.of(2026, 3, 9);

  @Mock private TransactionService transactionService;

  private CsvImportExportService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new CsvImportExportService(
            transactionService, Validation.buildDefaultValidatorFactory().getValidator());
    account = new Account("main");
  }

  private static Transaction transaction(double amount, String... tagNames) {
    LinkedHashSet<Tag> tags = new LinkedHashSet<>();
    for (String tagName : tagNames) {
      tags.add(new Tag(tagName));
    }
    return Transaction.builder()
        .payee("coffee")
        .type(TransactionType.EXPENSE)
        .amount(Money.money(amount))
        .date(DATE)
        .memo("morning")
        .tags(tags)
        .build();
  }

  private void givenExported(Transaction... transactions) {
    when(transactionService.list(any(), any())).thenReturn(List.of(transactions));
  }

  private String export(String separator, Boolean header, Boolean encrypted, String password) {
    return service.export(account, TransactionFilter.NONE, separator, header, encrypted, password);
  }

  @SuppressWarnings("unchecked")
  private List<Transaction> imported() {
    ArgumentCaptor<List<Transaction>> captor = ArgumentCaptor.forClass(List.class);
    verify(transactionService).addAll(eq(account), captor.capture());
    return captor.getValue();
  }

  @Test
  void exportWritesAHeaderAndOneRowPerTransaction() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(null, null, null, null).lines())
        .containsExactly(
            "Date,Payee,Type,Category,Amount,Tags,Memo",
            "09.03.2026,coffee,expense,,4.50,food,morning");
  }

  @Test
  void exportCanOmitTheHeader() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(null, false, null, null).lines())
        .containsExactly("09.03.2026,coffee,expense,,4.50,food,morning");
  }

  @Test
  void exportNamesTheCategory() {
    Transaction categorised = transaction(4.5);
    categorised.setCategory(
        new Category("Eating out", "Food", CategoryKind.EXPENSE, CategoryColor.ORANGE, "x", 0));
    givenExported(categorised);

    assertThat(export(null, false, null, null).lines())
        .containsExactly("09.03.2026,coffee,expense,Eating out,4.50,,morning");
  }

  @Test
  void importReadsTheCurrentHeaderWithACategoryNameAndAnyCaseOfType() {
    String csv =
        """
        Date,Payee,Type,Category,Amount,Tags,Memo
        09.03.2026,coffee,Expense,Eating out,4.50,food,morning
        01.03.2026,salary,income,,2000.00,,March
        """;

    assertThat(service.importCsv(account, csv, null, null, null)).isEqualTo(2);
    assertThat(imported())
        .extracting(
            Transaction::getPayee,
            Transaction::getType,
            t -> t.getCategory() == null ? null : t.getCategory().getName(),
            Transaction::getMemo)
        .containsExactly(
            Tuple.tuple("coffee", TransactionType.EXPENSE, "Eating out", "morning"),
            Tuple.tuple("salary", TransactionType.INCOME, null, "March"));
  }

  @Test
  void anOldExportImportsUnchangedAndUncategorised() {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        """;

    service.importCsv(account, csv, null, null, null);

    Transaction imported = imported().getFirst();
    assertThat(imported.getPayee()).isEqualTo("coffee");
    assertThat(imported.getType()).isEqualTo(TransactionType.EXPENSE);
    assertThat(imported.getMemo()).isEqualTo("morning");
    assertThat(imported.getTags()).extracting(Tag::getName).containsExactly("food");
    assertThat(imported.getDate()).isEqualTo(DATE);
    assertThat(imported.getCategory()).isNull();
  }

  @Test
  void anUnknownTypeNamesItsLine() {
    String csv = "Date,Payee,Type,Category,Amount,Tags,Memo\n09.03.2026,coffee,spend,,1.00,,\n";

    assertThatThrownBy(() -> service.importCsv(account, csv, null, null, null))
        .hasMessage("CSV line 2 has an invalid Type!");
  }

  @Test
  void aMismatchedHeaderNamesTheCurrentFormat() {
    assertThatThrownBy(() -> service.importCsv(account, "Payee,Amount\nx,1\n", null, null, null))
        .hasMessage(
            "CSV file does not contain correct headers! Expected Date, Payee, Type, Category,"
                + " Amount, Tags, Memo!");
  }

  @Test
  void exportHonoursACustomFieldSeparator() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(";", false, null, null).lines())
        .containsExactly("09.03.2026;coffee;expense;;4.50;food;morning");
  }

  @Test
  void exportJoinsMultipleTagsWithAHyphen() {
    givenExported(transaction(4.5, "food", "work"));

    assertThat(export(null, false, null, null)).contains("food-work");
  }

  @Test
  void exportRejectsAMultiCharacterSeparator() {
    assertThatThrownBy(() -> export("||", false, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("single character");
  }

  @Test
  void exportRejectsAReservedSeparator() {
    assertThatThrownBy(() -> export("\"", false, null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> export("\n", false, null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void exportRequiresAPasswordWhenEncrypting() {
    assertThatThrownBy(() -> export(null, null, true, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No password");
  }

  @Test
  void anEncryptedExportDecryptsBackToThePlaintext() {
    givenExported(transaction(4.5, "food"));
    String plain = export(null, null, null, null);

    String encrypted = export(null, null, true, PASSWORD);

    assertThat(encrypted).isNotEqualTo(plain);
    assertThat(CryptoUtilAesGcm.decrypt(PASSWORD, encrypted)).isEqualTo(plain);
  }

  @Test
  void importCreatesATransactionPerRow() throws Exception {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        salary,INCOME,2000.0,work,monthly,01.03.2026
        """;

    service.importCsv(account, (csv), null, null, null);

    assertThat(imported())
        .extracting(Transaction::getPayee, Transaction::getType, Transaction::getAmount)
        .containsExactly(
            Tuple.tuple("coffee", TransactionType.EXPENSE, Money.money(4.5)),
            Tuple.tuple("salary", TransactionType.INCOME, Money.money(2000)));
  }

  @Test
  void importParsesTheWireDateFormat() throws Exception {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        """;

    service.importCsv(account, (csv), null, null, null);

    Transaction imported = imported().getFirst();
    assertThat(imported.getDate()).isEqualTo(DATE);
  }

  @Test
  void importRejectsHeadersThatDoNotMatch() {
    String csv =
        """
        Title,Kind,Sum,Labels,Note,Day
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        """;

    assertThatThrownBy(() -> service.importCsv(account, (csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("headers");
  }

  @Test
  void aHeaderlessFileIsRejected() {
    String csv = "coffee,EXPENSE,4.50,food,morning,09.03.2026\n";

    assertThatThrownBy(() -> service.importCsv(account, (csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("headers");
  }

  @Test
  void importRejectsAnUnparseableAmount() {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,not-a-number,food,morning,09.03.2026
        """;

    assertThatThrownBy(() -> service.importCsv(account, (csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("CSV line 2 has an invalid Amount!");
  }

  @Test
  void aBadRowNamesItsLineAndImportsNothing() {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        tea,EXPENSE,3.00,food,afternoon,31.02.2026
        """;

    assertThatThrownBy(() -> service.importCsv(account, (csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("line 3");
    verify(transactionService, Mockito.never()).addAll(any(), any());
  }

  @Test
  void columnsMayComeInAnyOrderAndAByteOrderMarkIsIgnored() throws Exception {
    String csv =
        "\uFEFFDate,Amount,Name,Category,Description,Tags\n09.03.2026,4.50,coffee,EXPENSE,morning,food\n";

    service.importCsv(account, (csv), null, null, null);

    Transaction imported = imported().getFirst();
    assertThat(imported.getPayee()).isEqualTo("coffee");
    assertThat(imported.getDate()).isEqualTo(DATE);
  }

  @Test
  void cellsASpreadsheetWouldRunAsAFormulaAreGuardedOnExport() {
    Transaction formula = transaction(4.5);
    formula.setPayee("=HYPERLINK(\"http://evil.test\")");
    formula.setMemo("+1");
    givenExported(formula);

    assertThat(export(null, false, null, null))
        .startsWith("09.03.2026,\"'=HYPERLINK(\"\"http://evil.test\"\")\",expense,,4.50,,'+1");
  }

  @Test
  void aGuardedCellImportsAsTheOriginalText() {
    String csv =
        "Name,Category,Amount,Tags,Description,Date\n"
            + "'=SUM(A1),EXPENSE,1.00,,'''quoted,09.03.2026\n";

    service.importCsv(account, csv, null, null, null);

    assertThat(imported().getFirst().getPayee()).isEqualTo("=SUM(A1)");
    assertThat(imported().getFirst().getMemo()).isEqualTo("''quoted");
  }

  @Test
  void anInvalidDateNamesTheLineAndTheField() {
    String csv =
        "Name,Category,Amount,Tags,Description,Date\n" + "coffee,EXPENSE,1.00,,,2026-03-09\n";

    assertThatThrownBy(() -> service.importCsv(account, csv, null, null, null))
        .hasMessage("CSV line 2 has an invalid Date!");
  }

  @Test
  void tagEscapingRoundTripsBackslashesAndHyphens() {
    var tags = new LinkedHashSet<Tag>(List.of(new Tag("a-b"), new Tag("c\\d"), new Tag("e")));

    assertThat(CsvImportExportService.splitTags(CsvImportExportService.joinTags(tags)))
        .extracting(Tag::getName)
        .containsExactly("a-b", "c\\d", "e");
  }

  @Test
  void anExportFromBeforeTheEscapingStillImports() {
    assertThat(CsvImportExportService.splitTags("food-work"))
        .extracting(Tag::getName)
        .containsExactly("food", "work");
  }

  @Test
  void importRequiresAPasswordForAnEncryptedFile() {
    assertThatThrownBy(() -> service.importCsv(account, ("x"), null, true, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No password");
  }

  @Test
  void anEncryptedFileSurvivesAFullRoundTrip() throws Exception {
    givenExported(transaction(4.5, "food"));
    String encrypted = export(null, null, true, PASSWORD);

    service.importCsv(account, (encrypted), null, true, PASSWORD);

    Transaction imported = imported().getFirst();
    assertThat(imported.getPayee()).isEqualTo("coffee");
  }

  @Test
  void theWrongPasswordIsReported() {
    givenExported(transaction(4.5, "food"));
    String encrypted = export(null, null, true, PASSWORD);
    String file = (encrypted);

    assertThatThrownBy(() -> service.importCsv(account, file, null, true, "wrong password"))
        .isInstanceOf(WrongFilePasswordException.class);
  }

  @Test
  void corruptInputIsNotReportedAsAWrongPassword() {
    String file = "this is not base64 ciphertext at all";

    assertThatThrownBy(() -> service.importCsv(account, file, null, true, PASSWORD))
        .isNotInstanceOf(WrongFilePasswordException.class)
        .hasMessageContaining("not an encrypted");
  }

  @Test
  void aTagContainingAHyphenSurvivesARoundTrip() throws Exception {
    givenExported(transaction(4.5, "eating-out"));
    String csv = export(null, null, null, null);

    service.importCsv(account, (csv), null, null, null);

    Transaction imported = imported().getFirst();
    assertThat(imported.getTags()).extracting(Tag::getName).containsExactly("eating-out");
  }

  @Test
  void anUntaggedTransactionStaysUntaggedThroughARoundTrip() throws Exception {
    givenExported(transaction(4.5));
    String csv = export(null, null, null, null);

    service.importCsv(account, (csv), null, null, null);

    Transaction imported = imported().getFirst();
    assertThat(imported.getTags()).isEmpty();
  }
}
