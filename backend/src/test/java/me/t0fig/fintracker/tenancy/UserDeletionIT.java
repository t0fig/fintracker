package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class UserDeletionIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private UserService userService;

  private User persisted(String username) {
    return userRepository.save(new User(username, "kc-" + SEQ.incrementAndGet()));
  }

  @Test
  void deletingAUserRemovesOnlyTheirRows() {
    User doomed = persisted("doomed-" + SEQ.incrementAndGet());
    User survivor = persisted("survivor-" + SEQ.incrementAndGet());
    Long survivorAccountId = survivor.getAccounts().getFirst().getId();

    userService.deleteUserData(doomed.getUsername());

    assertThat(userRepository.findByKeycloakId(doomed.getKeycloakId())).isEmpty();
    assertThat(userRepository.findByKeycloakId(survivor.getKeycloakId())).isPresent();
    assertThat(accountRepository.findByIdAndOwner(survivorAccountId, survivor)).isPresent();
  }

  @Test
  void deletingAUserTakesTheirAccountsWithThem() {
    User doomed = persisted("doomed-" + SEQ.incrementAndGet());
    Long accountId = doomed.getAccounts().getFirst().getId();

    userService.deleteUserData(doomed.getUsername());

    assertThat(accountRepository.findByIdAndOwner(accountId, doomed)).isEmpty();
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
