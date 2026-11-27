package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.RepetitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RepetitionMaterializationScopingIT extends AbstractPostgresIT {

  @Autowired private UserRepository userRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private TransactionRepository transactionRepository;
  @Autowired private RepetitionService repetitionService;

  private static Repetition monthly(String who) {
    Repetition repetition =
        new Repetition(
            LocalDate.now().minusMonths(3),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    repetition.setTransaction(
        Transaction.builder()
            .payee("rent-" + who)
            .type(TransactionType.EXPENSE)
            .amount(new BigDecimal("800.00"))
            .date(LocalDate.of(2026, 1, 1))
            .memo("")
            .build());
    return repetition;
  }

  private Account accountOf(String who) {
    return userRepository
        .save(new User("scope-" + who, "kc-scope-" + who))
        .getAccounts()
        .getFirst();
  }

  @Test
  void addingARepetitionMaterializesOnlyThatRepetition() {
    Account bob = accountOf("bob-add");
    Repetition bobs = monthly("bob-add");
    bobs.setAccount(bob);
    repetitionRepository.save(bobs);
    Account alice = accountOf("alice-add");

    repetitionService.add(alice, monthly("alice-add"));

    assertThat(transactionRepository.findAllByAccount(bob)).isEmpty();
    assertThat(transactionRepository.findAllByAccount(alice))
        .hasSize(4)
        .allSatisfy(t -> assertThat(t.getPayee()).isEqualTo("rent-alice-add"));
  }
}
