package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class OwnDeletionIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private AccountService accountService;
  @Autowired private TagService tagService;
  @Autowired private TransactionService transactionService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private Long userId;
  private Long accountId;

  @BeforeEach
  void freshUser() {
    String id = "own-" + SEQ.incrementAndGet();
    User user = userRepository.save(new User(id, "kc-" + id));
    userId = user.getId();
    accountId = user.getAccounts().getFirst().getId();
  }

  private Account account() {
    return accountRepository.findById(accountId).orElseThrow();
  }

  private Transaction coffee(String... tags) {
    Transaction transaction =
        Transaction.builder()
            .name("coffee")
            .category(Category.EXPENSE)
            .amount(new BigDecimal("4.50"))
            .date(LocalDate.of(2026, 1, 1))
            .build();
    for (String tag : tags) {
      transaction.getTags().add(new Tag(tag));
    }
    return transaction;
  }

  private int count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Integer.class, args);
  }

  @Test
  void deletingATagRemovesItAndItsLinksButKeepsTheTransaction() {
    Long transactionId =
        transactions.execute(status -> transactionService.add(account(), coffee("food")));
    Long tagId = transactions.execute(status -> account().getTags().getFirst().getId());

    transactions.executeWithoutResult(status -> tagService.deleteByIdAndAccount(tagId, account()));

    assertThat(count("select count(*) from tags where id = ?", tagId)).isZero();
    assertThat(count("select count(*) from tag_transaction where tag_id = ?", tagId)).isZero();
    assertThat(count("select count(*) from transactions where id = ?", transactionId)).isOne();
  }

  @Test
  void deletingATransactionRemovesItAndItsLinksButKeepsTheTag() {
    Long transactionId =
        transactions.execute(status -> transactionService.add(account(), coffee("food")));

    transactions.executeWithoutResult(
        status -> transactionService.deleteTransactionByIdAndAccount(transactionId, account()));

    assertThat(count("select count(*) from transactions where id = ?", transactionId)).isZero();
    assertThat(
            count("select count(*) from tag_transaction where transaction_id = ?", transactionId))
        .isZero();
    assertThat(count("select count(*) from tags where account_id = ?", accountId)).isOne();
  }

  @Test
  void deletingARepetitionRemovesItAndItsTemplateButKeepsItsOccurrences() {
    Long repetitionId =
        transactions.execute(
            status -> {
              Repetition repetition =
                  new Repetition(
                      LocalDate.now().minusDays(1),
                      new RepetitionFrequencyDays(1),
                      new RepetitionEndAfterXTimes(2));
              repetition.setTransaction(coffee("rent"));
              return repetitionService.add(account(), repetition);
            });

    Long templateId =
        jdbc.queryForObject(
            "select transaction_id from repetitions where id = ?", Long.class, repetitionId);

    transactions.executeWithoutResult(
        status -> repetitionService.deleteByIdAndAccount(repetitionId, account()));

    assertThat(count("select count(*) from repetitions where id = ?", repetitionId)).isZero();
    assertThat(count("select count(*) from transactions where id = ?", templateId)).isZero();
    assertThat(count("select count(*) from transactions where account_id = ?", accountId))
        .isEqualTo(2);
  }

  @Test
  void deletingAnAccountRemovesEverythingInIt() {
    Long savingsId =
        transactions.execute(
            status -> accountService.add("SAVINGS", userRepository.findById(userId).orElseThrow()));
    transactions.executeWithoutResult(
        status ->
            transactionService.add(
                accountRepository.findById(savingsId).orElseThrow(), coffee("food")));

    transactions.executeWithoutResult(
        status ->
            accountService.deleteByIdAndOwner(
                savingsId, userRepository.findById(userId).orElseThrow()));

    assertThat(count("select count(*) from accounts where id = ?", savingsId)).isZero();
    assertThat(count("select count(*) from transactions where account_id = ?", savingsId)).isZero();
    assertThat(count("select count(*) from tags where account_id = ?", savingsId)).isZero();
    assertThat(Set.of(count("select count(*) from accounts where owner_id = ?", userId)))
        .containsExactly(1);
  }
}
