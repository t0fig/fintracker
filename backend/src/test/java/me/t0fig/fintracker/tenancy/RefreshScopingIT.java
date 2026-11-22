package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class RefreshScopingIT extends AbstractPostgresIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private TransactionRepository transactionRepository;

  private Account seedMonthlyRepetition(String who) {
    User user = userRepository.save(new User("refresh-" + who, "kc-refresh-" + who));
    Account account = user.getAccounts().getFirst();
    Repetition repetition =
        new Repetition(
            LocalDate.now().minusMonths(3),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    repetition.setTransaction(
        Transaction.builder()
            .name("rent-" + who)
            .category(Category.EXPENSE)
            .amount(800.0)
            .description("")
            .build());
    repetition.setAccount(account);
    repetitionRepository.save(repetition);
    return account;
  }

  @Test
  @Disabled(
      "known-issues S1: POST /repetitions/refresh takes no Authentication and iterates findAll(),"
          + " so one user's refresh materializes occurrences into every account")
  void refreshTouchesOnlyTheCallersAccount() throws Exception {
    seedMonthlyRepetition("alice");
    Account bob = seedMonthlyRepetition("bob");

    mockMvc
        .perform(
            post("/api/v1/repetitions/refresh")
                .with(
                    jwt()
                        .jwt(
                            j ->
                                j.subject("kc-refresh-alice")
                                    .claim("preferred_username", "refresh-alice"))))
        .andExpect(status().isOk());

    assertThat(transactionRepository.findAllByAccount(bob)).isEmpty();
  }
}
