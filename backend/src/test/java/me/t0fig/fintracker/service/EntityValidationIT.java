package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.ConstraintViolationException;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

// A CSV restore has no request body, so its rows are checked as CsvRowDTOs before any row is
// written. One bad row rejects the file.
class EntityValidationIT extends AbstractPostgresIT {

  @Autowired private UserRepository userRepository;
  @Autowired private TransactionService transactionService;
  @Autowired private CSVImportExportService csvService;

  @Test
  void anOversizedCsvFieldRejectsTheWholeImport() {
    Account account =
        userRepository
            .save(new User("entity-validation", "kc-entity-validation"))
            .getAccounts()
            .getFirst();
    String csv =
        "Name,Category,Amount,Tags,Description,Date\n"
            + "Fine,EXPENSE,1.00,,,01.11.2026\n"
            + "x".repeat(256)
            + ",EXPENSE,2.00,,,02.11.2026\n";

    assertThatThrownBy(() -> csvService.importCSV(account, csv, ",", false, null))
        .isInstanceOf(ConstraintViolationException.class)
        .hasMessageContaining("Transaction name (payee) must be at most 255 characters!");
    assertThat(transactionService.list(account, TransactionFilter.NONE)).isEmpty();
  }

  @Test
  void anOversizedTagRejectsTheWholeImport() {
    Account account =
        userRepository
            .save(new User("entity-validation-3", "kc-entity-validation-3"))
            .getAccounts()
            .getFirst();
    String csv =
        "Name,Category,Amount,Tags,Description,Date\n"
            + "Fine,EXPENSE,1.00,"
            + "t".repeat(256)
            + ",,01.11.2026\n";

    assertThatThrownBy(() -> csvService.importCSV(account, csv, ",", false, null))
        .isInstanceOf(ConstraintViolationException.class)
        .hasMessageContaining("Tag name must be at most 255 characters!");
    assertThat(transactionService.list(account, TransactionFilter.NONE)).isEmpty();
  }

  @Test
  void anOversizedCategoryRejectsTheWholeImport() {
    Account account =
        userRepository
            .save(new User("entity-validation-4", "kc-entity-validation-4"))
            .getAccounts()
            .getFirst();
    String csv =
        "Date,Payee,Type,Category,Amount,Tags,Memo\n01.11.2026,Shop,expense,"
            + "c".repeat(256)
            + ",1.00,,\n";

    assertThatThrownBy(() -> csvService.importCSV(account, csv, ",", false, null))
        .isInstanceOf(ConstraintViolationException.class)
        .hasMessageContaining("Category name must be at most 255 characters!");
    assertThat(transactionService.list(account, TransactionFilter.NONE)).isEmpty();
  }

  @Test
  void aNonPositiveAmountOrBlankPayeeInACsvRejectsTheImport() {
    Account account =
        userRepository
            .save(new User("entity-validation-2", "kc-entity-validation-2"))
            .getAccounts()
            .getFirst();
    for (String[] row :
        new String[][] {
          {"Refund,EXPENSE,-5.00,,,01.11.2026", "Transaction amount must be greater than 0!"},
          {
            "Yacht,EXPENSE,1000000000.00,,,01.11.2026",
            "Transaction amount must be less than 1000000000!"
          },
          {" ,EXPENSE,1.00,,,01.11.2026", "Transaction name (payee) is not provided!"}
        }) {
      String csv = "Name,Category,Amount,Tags,Description,Date\n" + row[0] + "\n";

      assertThatThrownBy(() -> csvService.importCSV(account, csv, ",", false, null))
          .hasMessageContaining(row[1]);
    }
    assertThat(transactionService.list(account, TransactionFilter.NONE)).isEmpty();
  }
}
