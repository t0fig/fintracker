package me.t0fig.fintracker.tenancy;

import static me.t0fig.fintracker.Money.money;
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
import me.t0fig.fintracker.service.RepetitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

// Materialization used to run for every account whenever any user added or
// edited a repetition, and on demand through POST /repetitions/refresh.
@AutoConfigureMockMvc
class RefreshScopingIT extends AbstractPostgresIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private TransactionRepository transactionRepository;
  @Autowired private RepetitionService repetitionService;

  private Repetition monthly(String who) {
    Repetition repetition =
        new Repetition(
            LocalDate.now().minusMonths(3),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    repetition.setTransaction(
        Transaction.builder()
            .name("rent-" + who)
            .category(Category.EXPENSE)
            .amount(money(800))
            .date(LocalDate.of(2026, 1, 1))
            .description("")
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

    repetitionService.add(accountOf("alice-add"), monthly("alice-add"));

    assertThat(transactionRepository.findAllByAccount(bob)).isEmpty();
  }

  @Test
  void thePublicRefreshEndpointIsGone() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/repetitions/refresh")
                .with(jwt().jwt(j -> j.subject("kc-scope-x").claim("preferred_username", "x"))))
        .andExpect(status().is4xxClientError());
  }
}
