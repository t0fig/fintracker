package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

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
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class UserDeletionIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private TagRepository tagRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private UserService userService;
  @Autowired private TransactionService transactionService;
  @Autowired private JdbcTemplate jdbc;

  private record Tenant(User user, long accountId, long tagId) {}

  private User persisted(String username) {
    return userRepository.save(new User(username, "kc-" + SEQ.incrementAndGet()));
  }

  private Transaction transaction(String name, String... tagNames) {
    Transaction transaction =
        Transaction.builder()
            .name(name)
            .category(Category.EXPENSE)
            .amount(10.0)
            .date(LocalDate.of(2026, 1, 1))
            .description("")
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
    long tagId = tagRepository.findByNameAndAccount("tag-" + suffix, account).orElseThrow().getId();

    Repetition repetition =
        new Repetition(
            LocalDate.of(2026, 1, 1), new RepetitionFrequencyMonths(1), new RepetitionEndNever());
    repetition.setTransaction(transaction("rep-" + suffix));
    repetition.setAccount(account);
    repetitionRepository.save(repetition);

    return new Tenant(user, account.getId(), tagId);
  }

  private int count(String sql, long id) {
    return jdbc.queryForObject(sql, Integer.class, id);
  }

  private java.util.List<Integer> footprint(Tenant tenant) {
    return java.util.List.of(
        count("select count(*) from accounts where id = ?", tenant.accountId()),
        count("select count(*) from transactions where account = ?", tenant.accountId()),
        count("select count(*) from tags where account = ?", tenant.accountId()),
        count("select count(*) from tag_transaction where tag_id = ?", tenant.tagId()),
        count("select count(*) from repetition where account = ?", tenant.accountId()));
  }

  @Test
  void deletingAUserRemovesEveryRowTheyOwnAndNothingElse() {
    Tenant doomed = seed("doomed");
    Tenant survivor = seed("survivor");
    assertThat(footprint(doomed)).as("seeded rows").containsOnly(1);

    userService.deleteUserData(doomed.user().getUsername());

    assertThat(userRepository.findByKeycloakId(doomed.user().getKeycloakId())).isEmpty();
    assertThat(footprint(doomed)).as("doomed rows").containsOnly(0);
    assertThat(userRepository.findByKeycloakId(survivor.user().getKeycloakId())).isPresent();
    assertThat(footprint(survivor)).as("survivor rows").containsOnly(1);
  }

  @Test
  @Disabled(
      "known-issues S1: deleteUserData deletes by username, which has no unique constraint, so"
          + " two users sharing a username are both destroyed. Only keycloakId is unique")
  void aSharedUsernameDoesNotDestroyTheOtherUser() {
    String shared = "collision-" + SEQ.incrementAndGet();
    User doomed = persisted(shared);
    User bystander = persisted(shared);

    userService.deleteUserData(doomed.getUsername());

    assertThat(userRepository.findByKeycloakId(bystander.getKeycloakId())).isPresent();
  }
}
