package me.t0fig.fintracker.service;

import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.RepetitionQueries;
import me.t0fig.fintracker.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

  private static final Logger log = LoggerFactory.getLogger(UserService.class);

  private final UserRepository userRepository;
  private final AccountRepository accountRepository;
  private final UserProvisioner userProvisioner;
  private final RepetitionQueries repetitionQueries;

  public UserService(
      UserRepository userRepository,
      AccountRepository accountRepository,
      UserProvisioner userProvisioner,
      RepetitionQueries repetitionQueries) {
    this.userRepository = userRepository;
    this.accountRepository = accountRepository;
    this.userProvisioner = userProvisioner;
    this.repetitionQueries = repetitionQueries;
  }

  public User getUser(Authentication auth) {
    if (!(auth instanceof JwtAuthenticationToken jwt)) {
      throw new IllegalStateException("Expected a JWT authentication!");
    }
    String keycloakId = jwt.getToken().getClaimAsString("sub");
    User user =
        userRepository
            .findByKeycloakId(keycloakId)
            .orElseGet(() -> provision(jwt.getName(), keycloakId));
    if (!user.getUsername().equals(jwt.getName())) {
      user.setUsername(jwt.getName());
    }
    return user;
  }

  private User provision(String username, String keycloakId) {
    try {
      userProvisioner.create(username, keycloakId);
    } catch (DataIntegrityViolationException alreadyProvisioned) {
      log.debug("User {} was provisioned by a concurrent request", keycloakId);
    }
    return userRepository.findByKeycloakId(keycloakId).orElseThrow();
  }

  public Account getCurrentAccountOfUser(Authentication auth) {
    return getUser(auth).getCurrentAccount();
  }

  public void setCurrentAccountOfUser(Long accountId, User user) {
    user.setCurrentAccount(
        accountRepository
            .findByIdAndOwner(accountId, user)
            .orElseThrow(() ->
                new NotFoundException(String.format("Account with id %d not found!", accountId))));
  }

  public void deleteUser(User user) {
    user.getAccounts().forEach(account -> repetitionQueries.deleteAllFor(account.getId()));
    userRepository.deleteById(user.getId());
  }
}
