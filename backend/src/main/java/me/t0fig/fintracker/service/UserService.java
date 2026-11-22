package me.t0fig.fintracker.service;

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

  UserRepository userRepository;

  AccountRepository accountRepository;

  public UserService(UserRepository userRepository, AccountRepository accountRepository) {
    this.userRepository = userRepository;
    this.accountRepository = accountRepository;
  }

  @Transactional
  public User getUser(Authentication auth) {
    if (!(auth instanceof JwtAuthenticationToken jwt)) {
      throw new IllegalArgumentException("Invalid token type!");
    }
    String keycloakId = jwt.getToken().getClaimAsString("sub");
    User user =
        userRepository
            .findByKeycloakId(keycloakId)
            .orElseGet(() -> userRepository.save(new User(jwt.getName(), keycloakId)));
    if (!user.getUsername().equals(jwt.getName())) {
      user.setUsername(jwt.getName());
      user = userRepository.save(user);
    }
    user.setSessionExpiryTime(jwt.getToken().getExpiresAt());
    return user;
  }

  public Account getCurrentAccountOfUser(Authentication auth) {
    return getUser(auth).getCurrentAccount();
  }

  public void setCurrentAccountOfUser(Long accountId, User user) {
    accountRepository
        .findByIdAndOwner(accountId, user)
        .ifPresentOrElse(
            a -> {
              user.setCurrentAccount(a);
              userRepository.save(user);
            },
            () -> {
              throw new IllegalArgumentException(
                  String.format(
                      "Account you want to switch to with id %d does not exist!", accountId));
            });
  }

  public void deleteUser(User user) {
    userRepository.deleteById(user.getId());
  }
}
