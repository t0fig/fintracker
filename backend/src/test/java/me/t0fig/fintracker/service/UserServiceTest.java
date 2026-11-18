package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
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
    return new JwtAuthenticationToken(jwt, java.util.List.of(), preferredUsername);
  }

  @Test
  void anUnknownSubjectIsProvisioned() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(new User(USERNAME, KEYCLOAK_ID)));

    service.getUser(auth);

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    assertThat(captor.getValue().getKeycloakId()).isEqualTo(KEYCLOAK_ID);
    assertThat(captor.getValue().getUsername()).isEqualTo(USERNAME);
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
  void anUnchangedUsernameIsNotRewritten() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.of(new User(USERNAME, KEYCLOAK_ID)));

    service.getUser(auth);

    verify(userRepository, never()).save(any(User.class));
  }

  @Test
  void theSessionExpiryIsTakenFromTheToken() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.of(new User(USERNAME, KEYCLOAK_ID)));

    assertThat(service.getUser(auth).getSessionExpiryTime())
        .isEqualTo(auth.getToken().getExpiresAt());
  }

  @Test
  void aMissingUserAfterProvisioningIsReportedAsNotFound() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.getUser(auth)).isInstanceOf(NotFoundException.class);
  }

  @Test
  void aNonJwtAuthenticationIsRejected() {
    Authentication auth = new UsernamePasswordAuthenticationToken("jane", "secret");

    assertThatThrownBy(() -> service.getUser(auth))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid token type");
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
  void switchingAccountRequiresOwnership() {
    User user = new User(USERNAME, KEYCLOAK_ID);
    when(accountRepository.findByIdAndOwner(99L, user)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.setCurrentAccountOfUser(99L, user))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("99");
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
  void deletionIsKeyedOnTheUsername() {
    service.deleteUserData(USERNAME);

    verify(userRepository).deleteByUsername(USERNAME);
  }

  @Test
  void resolvingAUserLooksUpTheSameRowTwice() {
    JwtAuthenticationToken auth = token(KEYCLOAK_ID, USERNAME);
    when(userRepository.findByKeycloakId(KEYCLOAK_ID))
        .thenReturn(Optional.of(new User(USERNAME, KEYCLOAK_ID)));

    service.getUser(auth);

    verify(userRepository, org.mockito.Mockito.times(2)).findByKeycloakId(KEYCLOAK_ID);
  }
}
