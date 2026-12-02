package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AccountOwnershipIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;

  private User persisted(String timeZone) {
    int n = SEQ.incrementAndGet();
    User user = new User("ownership-" + n, "kc-ownership-" + n);
    user.setTimeZone(timeZone);
    return userRepository.save(user);
  }

  @Test
  void theOwnerResolvesTheAccountWithTheirTimeZone() {
    User owner = persisted("Pacific/Kiritimati");
    Long accountId = owner.getAccounts().getFirst().getId();

    Account account =
        accountRepository
            .findByIdAndOwnerKeycloakId(accountId, owner.getKeycloakId())
            .orElseThrow();

    assertThat(account.getId()).isEqualTo(accountId);
    assertThat(account.getName()).isEqualTo(User.FIRST_ACCOUNT_NAME);
    assertThat(account.zone().getId()).isEqualTo("Pacific/Kiritimati");
    assertThat(account.getOwner().getId()).isEqualTo(owner.getId());
  }

  @Test
  void anotherSubjectDoesNotResolveTheAccount() {
    User owner = persisted("UTC");
    User stranger = persisted("UTC");
    Long accountId = owner.getAccounts().getFirst().getId();

    assertThat(accountRepository.findByIdAndOwnerKeycloakId(accountId, stranger.getKeycloakId()))
        .isEmpty();
    assertThat(accountRepository.findByIdAndOwnerKeycloakId(accountId, "kc-nobody")).isEmpty();
  }
}
