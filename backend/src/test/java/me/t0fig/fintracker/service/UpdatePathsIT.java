package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class UpdatePathsIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionRepository transactionRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private TransactionService transactionService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private AccountService accountService;
  @Autowired private RepetitionScheduler repetitionScheduler;
  @Autowired private TransactionTemplate transactions;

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
            .name(name)
            .category(Category.EXPENSE)
            .amount(new BigDecimal(amount))
            .date(LocalDate.of(2026, 1, 1))
            .description("")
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
    return transactions.execute(
        status ->
            transactionRepository.findAllByAccount(account()).stream()
                .filter(t -> t.getName().equals(name))
                .count());
  }

  @Test
  void updatingATransactionStoresItsFieldsAndReplacesItsTags() {
    Long id =
        transactions.execute(
            status -> transactionService.add(account(), transaction("coffee", "4.50", "food")));
    Transaction changes = transaction("tea", "3.20", "drinks", "morning");
    changes.setCategory(Category.INCOME);
    changes.setDate(LocalDate.of(2026, 2, 2));

    transactions.executeWithoutResult(
        status -> transactionService.updateByIdAndAccount(id, account(), changes));

    transactions.executeWithoutResult(
        status -> {
          Transaction stored = transactionService.getByIdAndAccount(id, account());
          assertThat(stored.getName()).isEqualTo("tea");
          assertThat(stored.getAmount()).isEqualByComparingTo("3.20");
          assertThat(stored.getCategory()).isEqualTo(Category.INCOME);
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
        transactions.execute(
            status ->
                repetitionService.add(account(), daily(start, transaction("rent", "800", "home"))));
    assertThat(occurrences("rent")).isEqualTo(3);

    Repetition changes = daily(start, transaction("rent", "850", "home", "fixed"));
    changes.setRepetitionFrequency(new RepetitionFrequencyMonths(1));
    transactions.executeWithoutResult(
        status -> repetitionService.updateByIdAndAccount(id, account(), changes));

    assertThat(occurrences("rent")).isEqualTo(3);
    transactions.executeWithoutResult(
        status -> {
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
    transactions.executeWithoutResult(
        status -> {
          Repetition repetition = daily(LocalDate.now().minusDays(1), transaction("gym", "20"));
          account().addRepetition(repetition);
          repetitionRepository.save(repetition);
        });
    assertThat(occurrences("gym")).isZero();

    repetitionScheduler.materializeAll();
    repetitionScheduler.materializeAll();

    assertThat(occurrences("gym")).isEqualTo(2);
  }

  @Test
  void renamingAnAccountIsStored() {
    transactions.executeWithoutResult(
        status ->
            accountService.renameByIdAndOwner(
                accountId, "MAIN", userRepository.findById(userId).orElseThrow()));

    assertThat(accountRepository.findById(accountId).orElseThrow().getName()).isEqualTo("MAIN");
  }
}
