package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

// The scheduler runs every four hours; a read must not wait for it.
class RecurringCatchUpIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;
  @Autowired private RepetitionQueries repetitionQueries;
  @Autowired private JdbcTemplate jdbc;

  private User user;
  private Account account;

  @BeforeEach
  void dueButNotMaterialized() {
    String id = "catch-up-" + SEQ.incrementAndGet();
    user = userRepository.save(new User(id, "kc-" + id));
    account = user.getAccounts().getFirst();
    Repetition daily =
        new Repetition(
            LocalDate.now().minusDays(2), new RepetitionFrequencyDays(1), new RepetitionEndNever());
    daily.setTransaction(
        Transaction.builder()
            .payee("Coffee")
            .type(TransactionType.EXPENSE)
            .amount(money("3.00"))
            .date(LocalDate.now())
            .build());
    daily.setAccountId(account.getId());
    repetitionQueries.insert(daily, Map.of());
  }

  private JwtAuthenticationToken token() {
    Jwt jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .subject(user.getKeycloakId())
            .claim("preferred_username", user.getUsername())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
    return new JwtAuthenticationToken(jwt, List.of(), user.getUsername());
  }

  private int occurrences() {
    return jdbc.queryForObject(
        "select count(*) from transactions where account_id = ? and payee = 'Coffee'",
        Integer.class,
        account.getId());
  }

  @Test
  void readingTheAccountAddsWhatIsDueFirst() throws Exception {
    assertThat(occurrences()).isZero();

    mockMvc
        .perform(
            get("/api/v1/accounts/{id}/transactions", account.getId())
                .param("start", LocalDate.now().minusDays(7).toString())
                .param("end", LocalDate.now().toString())
                .with(authentication(token())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(3));
  }

  @Test
  void readingAgainAddsNothingMore() throws Exception {
    for (int i = 0; i < 3; i++) {
      mockMvc
          .perform(
              get("/api/v1/accounts/{id}/categories", account.getId())
                  .with(authentication(token())))
          .andExpect(status().isOk());
    }

    assertThat(occurrences()).isEqualTo(3);
  }
}
