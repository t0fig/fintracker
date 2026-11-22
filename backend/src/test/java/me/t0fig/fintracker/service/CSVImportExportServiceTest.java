package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import me.t0fig.fintracker.exception.WrongFilePasswordException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.utility.CryptoUtilAesGcm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class CSVImportExportServiceTest {

  private static final String PASSWORD = "correct horse battery staple";
  private static final LocalDate DATE = LocalDate.of(2026, 3, 9);

  @Mock private TransactionService transactionService;

  private CSVImportExportService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new CSVImportExportService(transactionService);
    account = new Account("main");
  }

  private static Transaction transaction(double amount, String... tagNames) {
    LinkedHashSet<Tag> tags = new LinkedHashSet<>();
    for (String tagName : tagNames) {
      tags.add(new Tag(tagName));
    }
    return Transaction.builder()
        .name("coffee")
        .category(Category.EXPENSE)
        .amount(me.t0fig.fintracker.Money.money(amount))
        .date(DATE)
        .description("morning")
        .tags(tags)
        .build();
  }

  private void givenExported(Transaction... transactions) {
    when(transactionService.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(List.of(transactions));
  }

  private String export(String separator, Boolean header, Boolean encrypted, String password) {
    return service.export(
        account, null, null, null, null, null, null, separator, header, encrypted, password);
  }

  private static MockMultipartFile csvFile(String content) {
    return new MockMultipartFile("file", "data.csv", "text/csv", content.getBytes());
  }

  @Test
  void exportWritesAHeaderAndOneRowPerTransaction() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(null, null, null, null).lines())
        .containsExactly(
            "Name,Category,Amount,Tags,Description,Date",
            "coffee,EXPENSE,4.50,food,morning,09.03.2026");
  }

  @Test
  void exportCanOmitTheHeader() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(null, false, null, null).lines())
        .containsExactly("coffee,EXPENSE,4.50,food,morning,09.03.2026");
  }

  @Test
  void exportHonoursACustomFieldSeparator() {
    givenExported(transaction(4.5, "food"));

    assertThat(export(";", false, null, null).lines())
        .containsExactly("coffee;EXPENSE;4.50;food;morning;09.03.2026");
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
  void importRejectsANonCsvContentType() {
    MockMultipartFile file =
        new MockMultipartFile("file", "data.txt", "text/plain", "x".getBytes());

    assertThatThrownBy(() -> service.importCSV(account, file, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("csv");
  }

  @Test
  void importCreatesATransactionPerRow() throws Exception {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        salary,INCOME,2000.0,work,monthly,01.03.2026
        """;

    service.importCSV(account, csvFile(csv), null, null, null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService, org.mockito.Mockito.times(2)).add(eq(account), captor.capture());
    assertThat(captor.getAllValues())
        .extracting(Transaction::getName, Transaction::getCategory, Transaction::getAmount)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "coffee", Category.EXPENSE, me.t0fig.fintracker.Money.money(4.5)),
            org.assertj.core.groups.Tuple.tuple(
                "salary", Category.INCOME, me.t0fig.fintracker.Money.money(2000)));
  }

  @Test
  void importParsesTheWireDateFormat() throws Exception {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        """;

    service.importCSV(account, csvFile(csv), null, null, null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    assertThat(captor.getValue().getDate()).isEqualTo(DATE);
  }

  @Test
  void importRejectsHeadersThatDoNotMatch() {
    String csv =
        """
        Title,Kind,Sum,Labels,Note,Day
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        """;

    assertThatThrownBy(() -> service.importCSV(account, csvFile(csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("headers");
  }

  @Test
  void aHeaderlessFileIsRejected() {
    String csv = "coffee,EXPENSE,4.50,food,morning,09.03.2026\n";

    assertThatThrownBy(() -> service.importCSV(account, csvFile(csv), null, null, null))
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

    assertThatThrownBy(() -> service.importCSV(account, csvFile(csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("invalid data");
  }

  @Test
  void aBadRowNamesItsLineAndImportsNothing() {
    String csv =
        """
        Name,Category,Amount,Tags,Description,Date
        coffee,EXPENSE,4.50,food,morning,09.03.2026
        tea,EXPENSE,3.00,food,afternoon,31.02.2026
        """;

    assertThatThrownBy(() -> service.importCSV(account, csvFile(csv), null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("line 3");
    verify(transactionService, org.mockito.Mockito.never()).add(any(), any());
  }

  @Test
  void columnsMayComeInAnyOrderAndAByteOrderMarkIsIgnored() throws Exception {
    String csv =
        "\uFEFFDate,Amount,Name,Category,Description,Tags\n09.03.2026,4.50,coffee,EXPENSE,morning,food\n";

    service.importCSV(account, csvFile(csv), null, null, null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    assertThat(captor.getValue().getName()).isEqualTo("coffee");
    assertThat(captor.getValue().getDate()).isEqualTo(DATE);
  }

  @Test
  void aCsvFileIsRecognisedByItsNameWhateverItsContentType() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile(
            "file",
            "export.csv",
            "application/octet-stream",
            "Name,Category,Amount,Tags,Description,Date\n".getBytes());

    service.importCSV(account, file, null, null, null);

    verify(transactionService, org.mockito.Mockito.never()).add(any(), any());
  }

  @Test
  void tagEscapingRoundTripsBackslashesAndHyphens() {
    var tags = new LinkedHashSet<Tag>(List.of(new Tag("a-b"), new Tag("c\\d"), new Tag("e")));

    assertThat(CSVImportExportService.splitTags(CSVImportExportService.joinTags(tags)))
        .extracting(Tag::getName)
        .containsExactly("a-b", "c\\d", "e");
  }

  @Test
  void anExportFromBeforeTheEscapingStillImports() {
    assertThat(CSVImportExportService.splitTags("food-work"))
        .extracting(Tag::getName)
        .containsExactly("food", "work");
  }

  @Test
  void importRequiresAPasswordForAnEncryptedFile() {
    assertThatThrownBy(() -> service.importCSV(account, csvFile("x"), null, true, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No password");
  }

  @Test
  void anEncryptedFileSurvivesAFullRoundTrip() throws Exception {
    givenExported(transaction(4.5, "food"));
    String encrypted = export(null, null, true, PASSWORD);

    service.importCSV(account, csvFile(encrypted), null, true, PASSWORD);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    assertThat(captor.getValue().getName()).isEqualTo("coffee");
  }

  @Test
  void theWrongPasswordIsReported() {
    givenExported(transaction(4.5, "food"));
    String encrypted = export(null, null, true, PASSWORD);
    MockMultipartFile file = csvFile(encrypted);

    assertThatThrownBy(() -> service.importCSV(account, file, null, true, "wrong password"))
        .isInstanceOf(WrongFilePasswordException.class);
  }

  @Test
  void corruptInputIsNotReportedAsAWrongPassword() {
    MockMultipartFile file = csvFile("this is not base64 ciphertext at all");

    assertThatThrownBy(() -> service.importCSV(account, file, null, true, PASSWORD))
        .isNotInstanceOf(WrongFilePasswordException.class);
  }

  @Test
  void aTagContainingAHyphenSurvivesARoundTrip() throws Exception {
    givenExported(transaction(4.5, "eating-out"));
    String csv = export(null, null, null, null);

    service.importCSV(account, csvFile(csv), null, null, null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    assertThat(captor.getValue().getTags()).extracting(Tag::getName).containsExactly("eating-out");
  }

  @Test
  void anUntaggedTransactionStaysUntaggedThroughARoundTrip() throws Exception {
    givenExported(transaction(4.5));
    String csv = export(null, null, null, null);

    service.importCSV(account, csvFile(csv), null, null, null);

    ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
    verify(transactionService).add(eq(account), captor.capture());
    assertThat(captor.getValue().getTags()).isEmpty();
  }
}
