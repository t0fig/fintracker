package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class UpdatePathsIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private RepetitionQueries repetitionQueries;
  @Autowired private TransactionService transactionService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private AccountService accountService;
  @Autowired private RepetitionScheduler repetitionScheduler;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private Long userId;
  private Long accountId;

  @BeforeEach
  void freshUser() {
    String id = "update-" + SEQ.incrementAndGet();
    User user = userRepository.save(new User(id, "kc-" + id));
    userId = user.getId();
    accountId = user.getAccounts().getFirst().getId();
  }

  private Account account() {
    return accountRepository.findById(accountId).orElseThrow();
  }

  private static Transaction transaction(String name, String amount, String... tags) {
    Transaction transaction =
        Transaction.builder()
            .payee(name)
            .type(TransactionType.EXPENSE)
            .amount(new BigDecimal(amount))
            .date(LocalDate.of(2026, 1, 1))
            .memo("")
            .build();
    for (String tag : tags) {
      transaction.getTags().add(new Tag(tag));
    }
    return transaction;
  }

  private static Repetition daily(LocalDate start, Transaction template) {
    Repetition repetition =
        new Repetition(start, new RepetitionFrequencyDays(1), new RepetitionEndNever());
    repetition.setTransaction(template);
    return repetition;
  }

  private long occurrences(String name) {
    return transactionService.list(account(), TransactionFilter.NONE).stream()
        .filter(t -> t.getPayee().equals(name))
        .count();
  }

  @Test
  void updatingATransactionStoresItsFieldsAndReplacesItsTags() {
    Long id =
        transactions.execute(
            status -> transactionService.add(account(), transaction("coffee", "4.50", "food")));
    Transaction changes = transaction("tea", "3.20", "drinks", "morning");
    changes.setType(TransactionType.INCOME);
    changes.setDate(LocalDate.of(2026, 2, 2));

    transactions.executeWithoutResult(
        status -> transactionService.updateByIdAndAccount(id, account(), changes));

    transactions.executeWithoutResult(status -> {
      Transaction stored = transactionService.getByIdAndAccount(id, account());
      assertThat(stored.getPayee()).isEqualTo("tea");
      assertThat(stored.getAmount()).isEqualByComparingTo("3.20");
      assertThat(stored.getType()).isEqualTo(TransactionType.INCOME);
      assertThat(stored.getDate()).isEqualTo(LocalDate.of(2026, 2, 2));
      assertThat(stored.getTags())
          .extracting(Tag::getName)
          .containsExactlyInAnyOrder("drinks", "morning");
    });
  }

  @Test
  void updatingARepetitionChangesItsTemplateWithoutDuplicatingPastOccurrences() {
    LocalDate start = LocalDate.now().minusDays(2);
    Long id =
        transactions.execute(status ->
            repetitionService.add(account(), daily(start, transaction("rent", "800", "home"))));
    assertThat(occurrences("rent")).isEqualTo(3);

    Repetition changes = daily(start, transaction("rent", "850", "home", "fixed"));
    changes.setRepetitionFrequency(new RepetitionFrequencyMonths(1));
    transactions.executeWithoutResult(
        status -> repetitionService.updateByIdAndAccount(id, account(), changes));

    assertThat(occurrences("rent")).isEqualTo(3);
    transactions.executeWithoutResult(status -> {
      Repetition stored = repetitionService.getByIdAndAccount(id, account());
      assertThat(stored.getTransaction().getAmount()).isEqualByComparingTo("850");
      assertThat(stored.getTransaction().getTags())
          .extracting(Tag::getName)
          .containsExactlyInAnyOrder("home", "fixed");
      assertThat(stored.getRepetitionFrequency()).isInstanceOf(RepetitionFrequencyMonths.class);
    });
  }

  @Test
  void theScheduledRunMaterializesDueOccurrencesOnce() {
    Repetition repetition = daily(LocalDate.now().minusDays(1), transaction("gym", "20"));
    repetition.setAccountId(accountId);
    repetitionQueries.insert(repetition, Map.of());
    assertThat(occurrences("gym")).isZero();

    repetitionScheduler.materializeAll();
    repetitionScheduler.materializeAll();

    assertThat(occurrences("gym")).isEqualTo(2);
  }

  @Test
  void aStaleVersionIsRefused() {
    Long id = repetitionService.add(account(), daily(LocalDate.now(), transaction("swim", "5")));
    Repetition stale = repetitionService.getByIdAndAccount(id, account());
    repetitionService.updateByIdAndAccount(
        id, account(), daily(LocalDate.now(), transaction("swim", "6")));

    assertThatThrownBy(() -> repetitionQueries.recordOccurrence(stale, LocalDate.now()))
        .isInstanceOf(OptimisticLockingFailureException.class);
  }

  @Test
  void deletingARepetitionRemovesItsTemplateAndKeepsWhatItAdded() {
    Long id =
        repetitionService.add(
            account(), daily(LocalDate.now().minusDays(1), transaction("yoga", "9", "fit")));
    Long template = repetitionService.getByIdAndAccount(id, account()).getTransaction().getId();

    repetitionService.deleteByIdAndAccount(id, account());

    assertThat(occurrences("yoga")).isEqualTo(2);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from transactions where id = ?", Integer.class, template))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from tag_transaction where transaction_id = ?",
                Integer.class,
                template))
        .isZero();
  }

  @Test
  void renamingAnAccountAndChangingItsCurrencyIsStored() {
    transactions.executeWithoutResult(status ->
        accountService.updateByIdAndOwner(
            accountId, "MAIN", "SEK", userRepository.findById(userId).orElseThrow()));

    Account stored = accountRepository.findById(accountId).orElseThrow();
    assertThat(stored.getName()).isEqualTo("MAIN");
    assertThat(stored.getCurrency()).isEqualTo("SEK");
  }
}
