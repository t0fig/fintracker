package me.t0fig.fintracker.service;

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

  UserRepository userRepository;

  AccountRepository accountRepository;

  public UserService(UserRepository userRepository, AccountRepository accountRepository) {
    this.userRepository = userRepository;
    this.accountRepository = accountRepository;
  }

  @Transactional
  public User getUser(Authentication auth) {
    if (auth instanceof JwtAuthenticationToken jwt) {
      final String keycloakId = jwt.getToken().getClaimAsString("sub");
      userRepository
          .findByKeycloakId(keycloakId)
          .ifPresentOrElse(
              u -> {
                if (!u.getUsername().equals(jwt.getName())) {
                  u.setUsername(jwt.getName());
                  userRepository.save(u);
                }
              },
              () -> userRepository.save(new User(jwt.getName(), keycloakId)));
      User user =
          userRepository
              .findByKeycloakId(keycloakId)
              .orElseThrow(() -> new NotFoundException("User not found!"));
      user.setSessionExpiryTime(jwt.getToken().getExpiresAt());
      return user;
    } else {
      throw new IllegalArgumentException("Invalid token type!");
    }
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

  public void deleteUserData(String username) {
    userRepository.deleteByUsername(username);
  }
}
