package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.repository.AccountLocks;
import me.t0fig.fintracker.repository.BankImportSetupQueries;
import me.t0fig.fintracker.repository.TransactionQueries;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BankImportServiceTest {

  private static final String SAVED_LAYOUT =
      "Statement;Main\nDate;Payee;Amount;Info\n03.11.2026;Shop;-1,00;x\n";

  @Mock private TransactionService transactionService;
  @Mock private TransactionQueries transactionQueries;
  @Mock private AccountLocks accountLocks;
  @Mock private BankImportSetupQueries setups;

  private BankImportService service;
  private final Account account = new Account("main");

  @BeforeEach
  void setUp() {
    service = new BankImportService(transactionService, transactionQueries, accountLocks, setups);
  }

  @Test
  void thePreviewDetectsTheSeparatorAndGuessesTheMapping() {
    BankImportService.Preview preview =
        service.preview(
            account, "Date;Payee;Amount\n03.11.2026;Corner Market;-64,20\n", null, null, true);

    assertThat(preview.table().header()).containsExactly("Date", "Payee", "Amount");
    assertThat(preview.saved()).isFalse();
    assertThat(preview.guess().separator()).isEqualTo(';');
    assertThat(preview.guess().headerRow()).isEqualTo(1);
    assertThat(preview.guess().dateFormat()).isEqualTo(BankDateFormat.DAY_MONTH_YEAR_DOT);
    assertThat(preview.guess().amountColumn()).isEqualTo("Amount");
    assertThat(preview.guess().decimalComma()).isTrue();
  }

  @Test
  void aChosenHeaderLineDecidesTheColumns() {
    BankImportService.Preview preview =
        service.preview(
            account, "Statement;Main\nDate;Payee;Amount\n03.11.2026;Shop;-1,00\n", ';', 1, true);

    assertThat(preview.table().header()).containsExactly("Statement", "Main");
    assertThat(preview.table().rows()).hasSize(2);
    assertThat(preview.guess().headerRow()).isEqualTo(1);
  }

  @Test
  void aSavedSetupIsAppliedWithTheHeaderLineOfTheCurrentFile() {
    BankMapping saved =
        new BankMapping(
            ';',
            5,
            "Date",
            BankDateFormat.DAY_MONTH_YEAR_DOT,
            "Payee",
            "Info",
            "Amount",
            null,
            null,
            null,
            List.of(),
            true,
            false);
    when(setups.newest(eq(account), any()))
        .thenReturn(
            Optional.of(
                new BankImportSetup(
                    BankStatementParser.layout(';', List.of("Date", "Payee", "Amount", "Info")),
                    saved)));

    BankImportService.Preview preview =
        service.preview(
            account,
            "Period;Amount\n1.11.2026;5\nDate;Payee;Amount;Info\n03.11.2026;Shop;-1,00;x\n",
            null,
            null,
            true);

    assertThat(preview.saved()).isTrue();
    assertThat(preview.table().header()).containsExactly("Date", "Payee", "Amount", "Info");
    assertThat(preview.guess()).isEqualTo(saved.withHeaderRow(3));
  }

  @Test
  void aPreviewCanLeaveTheSavedSetupOut() {
    BankImportService.Preview preview = service.preview(account, SAVED_LAYOUT, null, null, false);

    assertThat(preview.saved()).isFalse();
    assertThat(preview.guess().memoColumn()).isNull();
    verifyNoInteractions(setups);
  }
}
