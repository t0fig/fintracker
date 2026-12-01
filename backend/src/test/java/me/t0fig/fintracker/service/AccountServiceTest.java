package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionQueries;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

  @Mock private AccountRepository accountRepository;
  @Mock private RepetitionQueries repetitionQueries;

  private AccountService service;
  private User user;

  @BeforeEach
  void setUp() {
    service = new AccountService(accountRepository, repetitionQueries);
    user = new User("jane", "kc-jane");
  }

  @Test
  void aDuplicateNameIsRejected() {
    when(accountRepository.existsByNameAndOwner("SAVINGS", user)).thenReturn(true);

    assertThatThrownBy(() -> service.add("SAVINGS", null, user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("already exists");
    verify(accountRepository, never()).save(any());
  }

  @Test
  void aNewAccountIsAttachedToItsOwner() {
    when(accountRepository.save(any(Account.class)))
        .thenAnswer(invocation -> {
          Account account = invocation.getArgument(0);
          account.setId(9L);
          return account;
        });

    assertThat(service.add("SAVINGS", null, user)).isEqualTo(9L);
    assertThat(user.getAccounts()).extracting(Account::getName).contains("SAVINGS");
  }

  @Test
  void aNewAccountDefaultsToDollarsAndAcceptsAnotherIsoCurrency() {
    when(accountRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    service.add("DOLLAR", null, user);
    service.add("EURO", "EUR", user);

    assertThat(user.getAccounts())
        .filteredOn(account -> !account.getName().equals(User.FIRST_ACCOUNT_NAME))
        .extracting(Account::getCurrency)
        .containsExactly("USD", "EUR");
  }

  @Test
  void anUnknownCurrencyIsRejected() {
    Account savings = new Account("SAVINGS");
    when(accountRepository.findByIdAndOwner(2L, user)).thenReturn(Optional.of(savings));

    assertThatThrownBy(() -> service.updateByIdAndOwner(2L, "SAVINGS", "XYZ", user))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Currency XYZ is not known!");
    assertThat(savings.getCurrency()).isEqualTo("USD");
  }

  @Test
  void aNewAccountStartsWithTheDefaultCategories() {
    Account account = new Account("SAVINGS");

    assertThat(account.getCategories())
        .extracting(Category::getName)
        .containsExactlyElementsOf(Category.defaults().stream().map(Category::getName).toList());
    assertThat(account.getCategories())
        .allSatisfy(c -> assertThat(c.getAccount()).isSameAs(account));
    assertThat(account.getCategories())
        .extracting(Category::getGroupName)
        .containsOnly("Income", "Housing", "Food", "Transport", "Leisure", "Other");
  }

  @Test
  void renamingAnUnknownAccountIsNotFound() {
    when(accountRepository.findByIdAndOwner(99L, user)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.updateByIdAndOwner(99L, "X", null, user))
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

    assertThatThrownBy(() -> service.updateByIdAndOwner(2L, "DEFAULT", null, user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("already exists");
    assertThat(savings.getName()).isEqualTo("SAVINGS");
  }

  @Test
  void renamingToTheSameNameIsAllowed() {
    Account savings = new Account("SAVINGS");
    when(accountRepository.findByIdAndOwner(2L, user)).thenReturn(Optional.of(savings));

    service.updateByIdAndOwner(2L, "SAVINGS", null, user);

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
