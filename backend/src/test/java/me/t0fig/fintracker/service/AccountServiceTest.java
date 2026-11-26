package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

  @Mock private AccountRepository accountRepository;

  private AccountService service;
  private User user;

  @BeforeEach
  void setUp() {
    service = new AccountService(accountRepository);
    user = new User("jane", "kc-jane");
  }

  @Test
  void aDuplicateNameIsRejected() {
    when(accountRepository.existsByNameAndOwner("SAVINGS", user)).thenReturn(true);

    assertThatThrownBy(() -> service.add("SAVINGS", user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("already exists");
    verify(accountRepository, never()).save(any());
  }

  @Test
  void aNewAccountIsAttachedToItsOwner() {
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(
            invocation -> {
              Account account = invocation.getArgument(0);
              account.setId(9L);
              return account;
            });

    assertThat(service.add("SAVINGS", user)).isEqualTo(9L);
    assertThat(user.getAccounts()).extracting(Account::getName).contains("SAVINGS");
  }

  @Test
  void renamingAnUnknownAccountIsNotFound() {
    when(accountRepository.findByIdAndOwner(99L, user)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.renameByIdAndOwner(99L, "X", user))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void deletingAnAccountDetachesItFromItsOwner() {
    Account extra = new Account("SAVINGS");
    user.addAccount(extra);
    when(accountRepository.findByIdAndOwner(2L, user)).thenReturn(Optional.of(extra));

    service.deleteByIdAndOwner(2L, user);

    assertThat(user.getAccounts()).doesNotContain(extra);
  }

  @Test
  void renamingToAnotherAccountsNameIsRejected() {
    Account savings = new Account("SAVINGS");
    when(accountRepository.findByIdAndOwner(2L, user)).thenReturn(Optional.of(savings));
    when(accountRepository.existsByNameAndOwner("DEFAULT", user)).thenReturn(true);

    assertThatThrownBy(() -> service.renameByIdAndOwner(2L, "DEFAULT", user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("already exists");
    assertThat(savings.getName()).isEqualTo("SAVINGS");
  }

  @Test
  void renamingToTheSameNameIsAllowed() {
    Account savings = new Account("SAVINGS");
    when(accountRepository.findByIdAndOwner(2L, user)).thenReturn(Optional.of(savings));

    service.renameByIdAndOwner(2L, "SAVINGS", user);

    assertThat(savings.getName()).isEqualTo("SAVINGS");
    verify(accountRepository, never()).existsByNameAndOwner(any(), any());
  }

  @Test
  void deletingTheCurrentAccountSwitchesToAnotherOne() {
    Account current = user.getCurrentAccount();
    Account other = new Account("SAVINGS");
    user.addAccount(other);
    when(accountRepository.findByIdAndOwner(1L, user)).thenReturn(Optional.of(current));

    service.deleteByIdAndOwner(1L, user);

    assertThat(user.getCurrentAccount()).isSameAs(other);
    assertThat(user.getAccounts()).containsExactly(other);
  }

  @Test
  void theOnlyAccountCannotBeDeleted() {
    Account only = user.getCurrentAccount();
    when(accountRepository.findByIdAndOwner(1L, user)).thenReturn(Optional.of(only));

    assertThatThrownBy(() -> service.deleteByIdAndOwner(1L, user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("only account");
    assertThat(user.getAccounts()).containsExactly(only);
  }
}
