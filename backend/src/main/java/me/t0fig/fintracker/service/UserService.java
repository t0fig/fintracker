package me.t0fig.fintracker.service;

import java.time.DateTimeException;
import java.time.ZoneId;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

  private final UserRepository userRepository;
  private final AccountRepository accountRepository;

  public UserService(UserRepository userRepository, AccountRepository accountRepository) {
    this.userRepository = userRepository;
    this.accountRepository = accountRepository;
  }

  public User getUser(Authentication auth) {
    JwtAuthenticationToken jwt = jwt(auth);
    String keycloakId = jwt.getToken().getSubject();
    User user =
        userRepository
            .findByKeycloakId(keycloakId)
            .orElseGet(() -> provision(jwt.getName(), keycloakId));
    if (!user.getUsername().equals(jwt.getName())) {
      user.setUsername(jwt.getName());
      userRepository.save(user);
    }
    return user;
  }

  private User provision(String username, String keycloakId) {
    if (!userRepository.insertIfAbsent(username, keycloakId)) {
      return userRepository.findByKeycloakId(keycloakId).orElseThrow();
    }
    User created = userRepository.findByKeycloakId(keycloakId).orElseThrow();
    Account first = new Account(User.FIRST_ACCOUNT_NAME);
    accountRepository.insert(first, created);
    created.addAccount(first);
    created.setCurrentAccount(first);
    return userRepository.save(created);
  }

  public Account getCurrentAccountOfUser(Authentication auth) {
    return getUser(auth).getCurrentAccount();
  }

  @Transactional(readOnly = true)
  public Account getAccount(Authentication auth, Long accountId) {
    return accountRepository
        .findByIdAndOwnerKeycloakId(accountId, jwt(auth).getToken().getSubject())
        .orElseThrow(
            () -> new NotFoundException(String.format("Account with id %d not found!", accountId)));
  }

  private static JwtAuthenticationToken jwt(Authentication auth) {
    if (!(auth instanceof JwtAuthenticationToken jwt)) {
      throw new IllegalStateException("Expected a JWT authentication!");
    }
    return jwt;
  }

  public void setCurrentAccountOfUser(Long accountId, User user) {
    user.setCurrentAccount(
        accountRepository
            .findByIdAndOwner(accountId, user)
            .orElseThrow(() ->
                new NotFoundException(String.format("Account with id %d not found!", accountId))));
    userRepository.save(user);
  }

  public void setTimeZone(User user, String timeZone) {
    try {
      user.setTimeZone(ZoneId.of(timeZone).getId());
    } catch (DateTimeException | NullPointerException e) {
      throw new InvalidInputException(String.format("Time zone %s is not known!", timeZone));
    }
    userRepository.save(user);
  }

  public void deleteUser(User user) {
    userRepository.deleteById(user.getId());
  }
}
