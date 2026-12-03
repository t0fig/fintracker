package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class BankImportIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionService transactionService;
  @Autowired private BankImportService bankImportService;
  @Autowired private CategoryService categoryService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private Long accountId;
  private Long groceries;

  @BeforeEach
  void freshAccount() {
    String id = "bank-" + SEQ.incrementAndGet();
    Account account = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
    accountId = account.getId();
    groceries =
        account.getCategories().stream()
            .filter(category -> category.getName().equals("Groceries"))
            .findFirst()
            .orElseThrow()
            .getId();
  }

  private Account account() {
    return accountRepository.findById(accountId).orElseThrow();
  }

  private void existing(
      String payee, TransactionType type, String amount, LocalDate date, Long category) {
    transactions.executeWithoutResult(status ->
        transactionService.add(
            account(),
            Transaction.builder()
                .payee(payee)
                .type(type)
                .amount(money(amount))
                .date(date)
                .category(category == null ? null : Category.reference(category))
                .build()));
  }

  private static BankRow row(String payee, String amount, TransactionType type, LocalDate date) {
    return new BankRow(date, payee, "", money(amount), type);
  }

  @Test
  void checkingMarksEachRowAndWritesNothing() {
    existing(
        "Corner Market", TransactionType.EXPENSE, "30.00", LocalDate.of(2026, 10, 20), groceries);
    existing("Employer Inc", TransactionType.INCOME, "3200.00", LocalDate.of(2026, 11, 1), null);

    List<PlannedRow> planned =
        bankImportService.plan(
            account(),
            List.of(
                row("corner market", "64.20", TransactionType.EXPENSE, LocalDate.of(2026, 11, 3)),
                row("EMPLOYER INC", "3200.00", TransactionType.INCOME, LocalDate.of(2026, 11, 1)),
                row("Bank", "0.00", TransactionType.INCOME, LocalDate.of(2026, 11, 2))));

    assertThat(planned)
        .extracting(PlannedRow::status, PlannedRow::categoryId)
        .containsExactly(
            tuple(PlannedRow.Status.NEW, groceries),
            tuple(PlannedRow.Status.DUPLICATE, null),
            tuple(PlannedRow.Status.ZERO, null));
    assertThat(BankImportService.Result.of(planned))
        .isEqualTo(new BankImportService.Result(1, 1, 1, 1));
    assertThat(
            jdbc.queryForObject(
                "select count(*) from transactions where account_id = ?", Integer.class, accountId))
        .isEqualTo(2);
  }

  @Test
  void duplicatesAndZeroRowsAreSkippedAndPayeesLearnTheirCategory() {
    existing(
        "Corner Market", TransactionType.EXPENSE, "30.00", LocalDate.of(2026, 10, 20), groceries);
    existing("Employer Inc", TransactionType.INCOME, "3200.00", LocalDate.of(2026, 11, 1), null);

    BankImportService.Result result =
        transactions.execute(status ->
            bankImportService.importRows(
                account(),
                List.of(
                    row(
                        "corner market",
                        "64.20",
                        TransactionType.EXPENSE,
                        LocalDate.of(2026, 11, 3)),
                    row(
                        "EMPLOYER INC",
                        "3200.00",
                        TransactionType.INCOME,
                        LocalDate.of(2026, 11, 1)),
                    row("Bank", "0.00", TransactionType.INCOME, LocalDate.of(2026, 11, 2)),
                    row("Kiosk", "2.00", TransactionType.EXPENSE, LocalDate.of(2026, 11, 2)))));

    assertThat(result).isEqualTo(new BankImportService.Result(2, 1, 1, 1));
    assertThat(
            jdbc.queryForObject(
                "select category_id from transactions where account_id = ? and payee = 'corner market'",
                Long.class,
                accountId))
        .isEqualTo(groceries);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from transactions where account_id = ?", Integer.class, accountId))
        .isEqualTo(4);
  }

  @Test
  void anotherAccountsHistoryNeitherDeduplicatesNorCategorises() {
    existing("Shop", TransactionType.EXPENSE, "10.00", LocalDate.of(2026, 11, 1), groceries);
    Long mine = accountId;
    freshAccount();

    BankImportService.Result result =
        transactions.execute(status ->
            bankImportService.importRows(
                account(),
                List.of(row("Shop", "10.00", TransactionType.EXPENSE, LocalDate.of(2026, 11, 1)))));

    assertThat(result).isEqualTo(new BankImportService.Result(1, 0, 0, 0));
    assertThat(mine).isNotEqualTo(accountId);
  }

  @Test
  void aSavedSetupIsFoundAgainByLayoutNewestFirstButNotByAnotherAccount() {
    BankMapping first = mapping(null);
    BankMapping newer = mapping("Info");
    transactions.executeWithoutResult(status ->
        bankImportService.importStatement(
            account(),
            new BankStatement(
                List.of(row("Shop", "1.00", TransactionType.EXPENSE, LocalDate.of(2026, 11, 1))),
                List.of(),
                "layout-a",
                first)));
    transactions.executeWithoutResult(status ->
        bankImportService.importStatement(
            account(), new BankStatement(List.of(), List.of(), "layout-a", newer)));

    assertThat(bankImportService.savedSetup(account(), List.of("layout-b", "layout-a")))
        .contains(new BankImportSetup("layout-a", newer));
    assertThat(bankImportService.savedSetup(account(), List.of("layout-b"))).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from transactions where account_id = ?", Integer.class, accountId))
        .isOne();

    freshAccount();
    assertThat(bankImportService.savedSetup(account(), List.of("layout-a"))).isEmpty();
  }

  private static BankMapping mapping(String memoColumn) {
    return new BankMapping(
        ';',
        3,
        "Date",
        BankDateFormat.DAY_MONTH_SHORT_YEAR_DOT,
        "Payee",
        memoColumn,
        "Amount",
        null,
        null,
        "D/C",
        List.of("D", "Debit"),
        true,
        false);
  }

  @Test
  void anEarlierIncomeDoesNotCategoriseASpendingRow() {
    Long salary =
        categoryService.getAllByAccount(account()).stream()
            .filter(category -> category.getName().equals("Salary"))
            .findFirst()
            .orElseThrow()
            .getId();
    existing("Employer Inc", TransactionType.INCOME, "3200.00", LocalDate.of(2026, 10, 1), salary);

    BankImportService.Result result =
        transactions.execute(status ->
            bankImportService.importRows(
                account(),
                List.of(
                    row(
                        "Employer Inc",
                        "5.00",
                        TransactionType.EXPENSE,
                        LocalDate.of(2026, 11, 3)))));

    assertThat(result.categorised()).isZero();
  }
}
