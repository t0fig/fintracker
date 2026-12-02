package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

  private static final String KEYCLOAK_ID = "8a47ebc0-0000-4000-8000-000000000001";
  private static final String USERNAME = "jane";

  @Mock private UserRepository userRepository;
  @Mock private AccountRepository accountRepository;

  private UserService service;

  @BeforeEach
  void setUp() {
    service = new UserService(userRepository, accountRepository);
  }

  private static JwtAuthenticationToken token(String subject, String preferredUsername) {
    Jwt jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .claim("sub", subject)
            .claim("preferred_username", preferredUsername)
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
    return new JwtAuthenticationToken(jwt, List.of(), preferredUsername);
  }

  @Test
  void anUnknownSubjectIsProvisionedWithAFirstAccount() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    User created = new User();
    created.setKeycloakId(KEYCLOAK_ID);
    created.setUsername(USERNAME);
    when(userRepository.insertIfAbsent(USERNAME, KEYCLOAK_ID)).thenReturn(true);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(created));
    when(userRepository.save(created)).thenReturn(created);

    User user = service.getUser(auth);

    assertThat(user.getCurrentAccount().getName()).isEqualTo(User.FIRST_ACCOUNT_NAME);
    verify(accountRepository).insert(user.getCurrentAccount(), created);
  }

  @Test
  void aConcurrentFirstRequestUsesTheRowTheOtherOneCreated() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    User createdElsewhere = new User(USERNAME, KEYCLOAK_ID);
    when(userRepository.insertIfAbsent(USERNAME, KEYCLOAK_ID)).thenReturn(false);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(createdElsewhere));

    assertThat(service.getUser(auth)).isSameAs(createdElsewhere);
    verify(accountRepository, Mockito.never()).insert(Mockito.any(), Mockito.any());
  }

  @Test
  void aRenamedUserIsUpdatedFromThePreferredUsernameClaim() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, "jane.renamed");
    User stored = new User(USERNAME, KEYCLOAK_ID);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID)).thenReturn(Optional.of(stored));

    service.getUser(auth);

    assertThat(stored.getUsername()).isEqualTo("jane.renamed");
    verify(userRepository).save(stored);
  }

  @Test
  void resolvingAKnownUserWritesNothing() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.of(new User(USERNAME, KEYCLOAK_ID)));

    service.getUser(auth);

    verify(userRepository).findByKeycloakId(KEYCLOAK_ID);
    Mockito.verifyNoMoreInteractions(userRepository);
  }

  @Test
  void aNonJwtAuthenticationIsRejected() {
    Authentication auth = new UsernamePasswordAuthenticationToken("jane", "secret");

    assertThatThrownBy(() -> service.getUser(auth))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Expected a JWT");
  }

  @Test
  void theCurrentAccountComesFromTheResolvedUser() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    User stored = new User(USERNAME, KEYCLOAK_ID);
    Account current = new Account("main");
    stored.setCurrentAccount(current);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID)).thenReturn(Optional.of(stored));

    assertThat(service.getCurrentAccountOfUser(auth)).isSameAs(current);
  }

  @Test
  void anAccountIsResolvedByOneOwnershipQueryWithoutLoadingTheUser() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    Account owned = new Account("main");
    when(accountRepository.findByIdAndOwnerKeycloakId(5L, KEYCLOAK_ID))
        .thenReturn(Optional.of(owned));

    assertThat(service.getAccount(auth, 5L)).isSameAs(owned);
    Mockito.verifyNoInteractions(userRepository);
  }

  @Test
  void anAccountTheSubjectDoesNotOwnIsNotFound() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(accountRepository.findByIdAndOwnerKeycloakId(5L, KEYCLOAK_ID))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getAccount(auth, 5L))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Account with id 5 not found!");
  }

  @Test
  void switchingAccountRequiresOwnership() {
    User user = new User(USERNAME, KEYCLOAK_ID);
    when(accountRepository.findByIdAndOwner(99L, user)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.setCurrentAccountOfUser(99L, user))
        .isInstanceOf(NotFoundException.class)
        .hasMessage("Account with id 99 not found!");
  }

  @Test
  void switchingAccountStoresTheOwnedAccount() {
    User user = new User(USERNAME, KEYCLOAK_ID);
    Account owned = new Account("savings");
    when(accountRepository.findByIdAndOwner(1L, user)).thenReturn(Optional.of(owned));

    service.setCurrentAccountOfUser(1L, user);

    assertThat(user.getCurrentAccount()).isSameAs(owned);
    verify(userRepository).save(user);
  }

  @Test
  void deletionRemovesExactlyThatUser() {
    User user = new User(USERNAME, KEYCLOAK_ID);
    user.setId(7L);

    service.deleteUser(user);

    verify(userRepository).deleteById(7L);
  }
}
