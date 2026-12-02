package me.t0fig.fintracker.tenancy;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.Templates;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.TagQueries;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class UserDeletionIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private TagQueries tagQueries;
  @Autowired private RepetitionQueries repetitionQueries;
  @Autowired private UserService userService;
  @Autowired private TransactionService transactionService;
  @Autowired private JdbcTemplate jdbc;

  private record Tenant(User user, long accountId, long tagId, String template) {}

  private User persisted(String username) {
    return userRepository.save(new User(username, "kc-" + SEQ.incrementAndGet()));
  }

  private Transaction transaction(String name, String... tagNames) {
    Transaction transaction =
        Transaction.builder()
            .payee(name)
            .type(TransactionType.EXPENSE)
            .amount(money(10))
            .date(LocalDate.of(2026, 1, 1))
            .memo("")
            .build();
    for (String tagName : tagNames) {
      transaction.getTags().add(new Tag(tagName));
    }
    return transaction;
  }

  private Tenant seed(String who) {
    String suffix = who + "-" + SEQ.incrementAndGet();
    User user = persisted("user-" + suffix);
    Account account = user.getAccounts().getFirst();
    transactionService.add(account, transaction("tx-" + suffix, "tag-" + suffix));
    long tagId = tagQueries.byName("tag-" + suffix, account).orElseThrow().getId();

    Repetition repetition =
        new Repetition(
            LocalDate.of(2026, 1, 1), new RepetitionFrequencyMonths(1), new RepetitionEndNever());
    repetition.setTemplate(Templates.from(transaction("rep-" + suffix)));
    repetition.setAccountId(account.getId());
    repetitionQueries.insert(repetition, Map.of());

    return new Tenant(user, account.getId(), tagId, "rep-" + suffix);
  }

  private int count(String sql, Object id) {
    return jdbc.queryForObject(sql, Integer.class, id);
  }

  private List<Integer> footprint(Tenant tenant) {
    return List.of(
        count("select count(*) from accounts where id = ?", tenant.accountId()),
        count("select count(*) from transactions where account_id = ?", tenant.accountId()),
        count("select count(*) from tags where account_id = ?", tenant.accountId()),
        count("select count(*) from tag_transaction where tag_id = ?", tenant.tagId()),
        count("select count(*) from repetitions where account_id = ?", tenant.accountId()),
        count("select count(*) from repetitions where payee = ?", tenant.template()));
  }

  @Test
  void deletingAUserRemovesEveryRowTheyOwnAndNothingElse() {
    Tenant doomed = seed("doomed");
    Tenant survivor = seed("survivor");
    assertThat(footprint(doomed)).as("seeded rows").containsOnly(1);

    userService.deleteUser(doomed.user());

    assertThat(userRepository.findByKeycloakId(doomed.user().getKeycloakId())).isEmpty();
    assertThat(footprint(doomed)).as("doomed rows").containsOnly(0);
    assertThat(userRepository.findByKeycloakId(survivor.user().getKeycloakId())).isPresent();
    assertThat(footprint(survivor)).as("survivor rows").containsOnly(1);
  }

  @Test
  void aSharedUsernameDoesNotDestroyTheOtherUser() {
    String shared = "collision-" + SEQ.incrementAndGet();
    User doomed = persisted(shared);
    User bystander = persisted(shared);

    userService.deleteUser(doomed);

    assertThat(userRepository.findByKeycloakId(doomed.getKeycloakId())).isEmpty();
    assertThat(userRepository.findByKeycloakId(bystander.getKeycloakId())).isPresent();
  }
}
