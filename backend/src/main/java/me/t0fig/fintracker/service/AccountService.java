package me.t0fig.fintracker.service;

import java.util.List;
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

  AccountRepository accountRepository;
  UserRepository userRepository;

  public AccountService(AccountRepository accountRepository, UserRepository userRepository) {
    this.accountRepository = accountRepository;
    this.userRepository = userRepository;
  }

  @Transactional(readOnly = true)
  public List<Account> getAllByOwner(User user) {
    return accountRepository.findAllByOwner(user);
  }

  public Account getByIdAndOwner(Long id, User user) {
    return accountRepository
        .findByIdAndOwner(id, user)
        .orElseThrow(
            () -> new NotFoundException(String.format("Account with id %d not found!", id)));
  }

  public Long add(String accountName, User user) {
    if (accountRepository.existsAccountByNameAndOwner(accountName, user)) {
      throw new IllegalArgumentException(
          String.format("Account with name %s already exists!", accountName));
    }
    Account account = accountRepository.save(new Account(accountName));
    user.addAccount(account);
    userRepository.save(user);
    return account.getId();
  }

  public void renameByIdAndOwner(Long id, String newName, User user) {
    accountRepository
        .findByIdAndOwner(id, user)
        .ifPresentOrElse(
            account -> {
              account.setName(newName);
              accountRepository.save(account);
            },
            () -> {
              throw new NotFoundException(String.format("Account with id %d not found!", id));
            });
  }

  public void deleteByIdAndOwner(Long id, User user) {
    Account account =
        accountRepository
            .findByIdAndOwner(id, user)
            .orElseThrow(
                () -> new NotFoundException(String.format("Account with id %d not found!", id)));
    if (account.equals(user.getCurrentAccount())) {
      Account next =
          user.getAccounts().stream()
              .filter(a -> !a.equals(account))
              .findFirst()
              .orElseThrow(
                  () -> new IllegalArgumentException("You cannot delete your only account!"));
      user.setCurrentAccount(next);
    }
    user.removeAccount(account);
    userRepository.save(user);
  }
}
