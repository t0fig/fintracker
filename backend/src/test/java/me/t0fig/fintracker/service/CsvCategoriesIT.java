package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class CsvCategoriesIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();
  private static final String HEADER = "Date,Payee,Type,Category,Amount,Tags,Memo\n";

  @Autowired private UserRepository userRepository;
  @Autowired private CSVImportExportService csvService;
  @Autowired private CategoryService categoryService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private Account account;

  @BeforeEach
  void freshAccount() {
    String id = "csv-categories-" + SEQ.incrementAndGet();
    account = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
  }

  private int count(String sql) {
    return jdbc.queryForObject(sql, Integer.class, account.getId());
  }

  @Test
  void rowsJoinExistingCategoriesAndAnUnknownNameIsCreatedOnce() {
    String csv =
        HEADER
            + "01.11.2026,REWE,expense,Groceries,30.00,,\n"
            + "02.11.2026,Client A,income,Freelance,500.00,,\n"
            + "03.11.2026,Client B,income,Freelance,250.00,,\n"
            + "04.11.2026,Kiosk,expense,,2.00,,\n";

    csvService.importCSV(account, csv, ",", false, null);

    assertThat(
            count(
                "select count(*) from transactions t join categories c on c.id = t.category_id"
                    + " where t.account_id = ? and c.name = 'Groceries'"))
        .isOne();
    assertThat(count("select count(*) from categories where account_id = ? and name = 'Freelance'"))
        .isOne();
    assertThat(
            count(
                "select count(*) from transactions t join categories c on c.id = t.category_id"
                    + " where t.account_id = ? and c.name = 'Freelance' and c.kind = 'INCOME'"))
        .isEqualTo(2);
    assertThat(
            count("select count(*) from transactions where account_id = ? and category_id is null"))
        .isOne();
  }

  @Test
  void aRowWhoseTypeContradictsItsCategoryRejectsTheWholeFile() {
    String csv =
        HEADER
            + "01.11.2026,REWE,expense,Groceries,30.00,,\n"
            + "02.11.2026,Refund,income,Groceries,5.00,,\n"
            + "03.11.2026,Client,income,Freelance,500.00,,\n";

    assertThatThrownBy(() -> csvService.importCSV(account, csv, ",", false, null))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category Groceries is for expense transactions!");

    assertThat(count("select count(*) from transactions where account_id = ?")).isZero();
    assertThat(count("select count(*) from categories where account_id = ?"))
        .isEqualTo(Category.defaults().size());
  }

  @Test
  void anExportedFileImportsBackIntoTheSameCategories() {
    csvService.importCSV(
        account,
        HEADER + "01.11.2026,REWE,expense,Groceries,30.00,food,weekly\n",
        ",",
        false,
        null);
    String exported =
        transactions.execute(
            status -> csvService.export(account, TransactionFilter.NONE, ",", true, false, null));

    csvService.importCSV(account, exported, ",", false, null);

    assertThat(exported.lines())
        .containsExactly(
            "Date,Payee,Type,Category,Amount,Tags,Memo",
            "01.11.2026,REWE,expense,Groceries,30.00,food,weekly");
    assertThat(
            count(
                "select count(*) from transactions t join categories c on c.id = t.category_id"
                    + " where t.account_id = ? and c.name = 'Groceries'"))
        .isEqualTo(2);
    assertThat(categoryService.getAllByAccount(account)).hasSize(Category.defaults().size());
  }
}
