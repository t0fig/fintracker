package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

// Each test keeps the first write's transaction open until the second write is
// blocked or finished, so the outcome does not depend on thread timing.
class AccountWriteLockIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();
  private static final String CSV =
      "Date,Payee,Type,Category,Amount,Tags,Memo\n01.11.2026,Client,income,Freelance,500.00,,\n";

  @Autowired private UserRepository userRepository;
  @Autowired private RepetitionQueries repetitionQueries;
  @Autowired private BankImportService bankImportService;
  @Autowired private CSVImportExportService csvService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private final ExecutorService pool = Executors.newFixedThreadPool(2);
  private Account account;

  @BeforeEach
  void freshAccount() {
    String id = "write-lock-" + SEQ.incrementAndGet();
    account = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst();
  }

  @AfterEach
  void stopPool() {
    pool.shutdownNow();
  }

  private <T> T secondWhileFirstIsOpen(Runnable first, Callable<T> second) throws Exception {
    CountDownLatch written = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    Future<?> holder =
        pool.submit(() ->
            transactions.executeWithoutResult(status -> {
              first.run();
              written.countDown();
              awaitQuietly(release);
            }));
    assertThat(written.await(10, TimeUnit.SECONDS)).isTrue();
    Future<T> contender = pool.submit(() -> transactions.execute(status -> call(second)));
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
    while (!contender.isDone() && !waitingOnALock() && System.nanoTime() < deadline) {
      Thread.sleep(20);
    }
    release.countDown();
    holder.get(10, TimeUnit.SECONDS);
    return contender.get(10, TimeUnit.SECONDS);
  }

  private boolean waitingOnALock() {
    return jdbc.queryForObject("select count(*) from pg_locks where not granted", Integer.class)
        > 0;
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(10, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static <T> T call(Callable<T> callable) {
    try {
      return callable.call();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private int count(String sql) {
    return jdbc.queryForObject(sql, Integer.class, account.getId());
  }

  @Test
  void twoImportsOfTheSameStatementAddItOnce() throws Exception {
    List<BankRow> rows =
        List.of(
            new BankRow(
                LocalDate.of(2026, 11, 3), "Kiosk", "", money("2.00"), TransactionType.EXPENSE),
            new BankRow(
                LocalDate.of(2026, 11, 4), "Cafe", "", money("3.50"), TransactionType.EXPENSE));

    BankImportService.Result second =
        secondWhileFirstIsOpen(
            () -> bankImportService.importRows(account, rows),
            () -> bankImportService.importRows(account, rows));

    assertThat(second.duplicates()).isEqualTo(2);
    assertThat(count("select count(*) from transactions where account_id = ?")).isEqualTo(2);
  }

  @Test
  void twoRestoresCreatingTheSameCategoryBothSucceed() throws Exception {
    secondWhileFirstIsOpen(
        () -> csvService.importCSV(account, CSV, ",", false, null),
        () -> {
          csvService.importCSV(account, CSV, ",", false, null);
          return null;
        });

    assertThat(count("select count(*) from categories where account_id = ? and name = 'Freelance'"))
        .isOne();
    assertThat(count("select count(*) from transactions where account_id = ?")).isEqualTo(2);
  }

  @Test
  void twoMaterializationsOfOneRecurringItemAddEachOccurrenceOnce() throws Exception {
    Repetition repetition =
        new Repetition(
            LocalDate.now().minusMonths(2),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    repetition.setTransaction(
        Transaction.builder()
            .payee("Rent")
            .type(TransactionType.EXPENSE)
            .amount(money("800.00"))
            .date(LocalDate.now())
            .memo("")
            .build());
    repetition.setAccountId(account.getId());
    Long id = repetitionQueries.insert(repetition, Map.of());

    secondWhileFirstIsOpen(
        () -> repetitionService.materializeById(id),
        () -> {
          repetitionService.materializeById(id);
          return null;
        });

    assertThat(count("select count(*) from transactions where account_id = ? and payee = 'Rent'"))
        .isEqualTo(3);
  }
}
