package me.t0fig.fintracker.service;

import java.util.Currency;
import java.util.List;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AccountService {

  private final AccountRepository accountRepository;
  private final UserRepository userRepository;

  public AccountService(AccountRepository accountRepository, UserRepository userRepository) {
    this.accountRepository = accountRepository;
    this.userRepository = userRepository;
  }

  @Transactional(readOnly = true)
  public List<Account> getAllByOwner(User user) {
    return accountRepository.findAllByOwner(user);
  }

  @Transactional(readOnly = true)
  public Account getByIdAndOwner(Long id, User user) {
    return accountRepository
        .findByIdAndOwner(id, user)
        .orElseThrow(
            () -> new NotFoundException(String.format("Account with id %d not found!", id)));
  }

  public Long add(String accountName, String currency, User user) {
    if (accountRepository.existsByNameAndOwner(accountName, user)) {
      throw new InvalidInputException(
          String.format("Account with name %s already exists!", accountName));
    }
    Account account = new Account(accountName);
    if (currency != null) {
      account.setCurrency(validCurrency(currency));
    }
    Long id = accountRepository.insert(account, user);
    user.addAccount(account);
    return id;
  }

  public void updateByIdAndOwner(Long id, String newName, String currency, User user) {
    Account account = getByIdAndOwner(id, user);
    if (!account.getName().equals(newName)
        && accountRepository.existsByNameAndOwner(newName, user)) {
      throw new InvalidInputException(
          String.format("Account with name %s already exists!", newName));
    }
    account.setName(newName);
    if (currency != null) {
      account.setCurrency(validCurrency(currency));
    }
    accountRepository.update(account);
  }

  private static String validCurrency(String code) {
    boolean known =
        Currency.getAvailableCurrencies().stream()
            .anyMatch(currency -> currency.getCurrencyCode().equals(code));
    if (!known) {
      throw new InvalidInputException(String.format("Currency %s is not known!", code));
    }
    return code;
  }

  public void deleteByIdAndOwner(Long id, User user) {
    Account account = getByIdAndOwner(id, user);
    if (account.equals(user.getCurrentAccount())) {
      Account next =
          user.getAccounts().stream()
              .filter(a -> !a.equals(account))
              .findFirst()
              .orElseThrow(() -> new InvalidInputException("You cannot delete your only account!"));
      user.setCurrentAccount(next);
      userRepository.save(user);
    }
    accountRepository.delete(account.getId());
    user.getAccounts().remove(account);
  }
}
