package me.t0fig.fintracker.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.ConstraintViolationException;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.CSVImportExportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

// CSV import builds entities without a request DTO, so the column limits are
// enforced on the entities when they are persisted. One bad row rejects the file.
class EntityValidationIT extends AbstractPostgresIT {

  @Autowired private UserRepository userRepository;
  @Autowired private TransactionRepository transactionRepository;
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
    var file = new MockMultipartFile("file", "import.csv", "text/csv", csv.getBytes());

    // Checked at commit, so Spring wraps it; ExceptionHandlerAdvise unwraps it
    // into a 400.
    assertThatThrownBy(() -> csvService.importCSV(account, file, ",", false, null))
        .rootCause()
        .isInstanceOf(ConstraintViolationException.class)
        .hasMessageContaining("Transaction name must be at most 255 characters!");
    assertThat(transactionRepository.findAllByAccount(account)).isEmpty();
  }

  @Test
  void aNonPositiveAmountOrBlankNameInACsvRejectsTheImport() {
    Account account =
        userRepository
            .save(new User("entity-validation-2", "kc-entity-validation-2"))
            .getAccounts()
            .getFirst();
    for (String[] row :
        new String[][] {
          {"Refund,EXPENSE,-5.00,,,01.11.2026", "Transaction amount must be greater than 0!"},
          {" ,EXPENSE,1.00,,,01.11.2026", "Transaction name is not provided!"}
        }) {
      var file =
          new MockMultipartFile(
              "file",
              "import.csv",
              "text/csv",
              ("Name,Category,Amount,Tags,Description,Date\n" + row[0] + "\n").getBytes());

      assertThatThrownBy(() -> csvService.importCSV(account, file, ",", false, null))
          .rootCause()
          .hasMessageContaining(row[1]);
    }
    assertThat(transactionRepository.findAllByAccount(account)).isEmpty();
  }
}
