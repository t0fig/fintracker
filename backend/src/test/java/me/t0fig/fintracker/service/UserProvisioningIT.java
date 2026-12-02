package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Account;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

// The first requests of a new user arrive together (Home fires a dozen); they once exhausted
// the connection pool by each holding one connection while asking for a second.
class UserProvisioningIT extends AbstractPostgresIT {

  private static final int REQUESTS = 24;

  @Autowired private UserService userService;
  @Autowired private JdbcTemplate jdbc;

  private static JwtAuthenticationToken token(String subject) {
    Jwt jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .claim("sub", subject)
            .claim("preferred_username", "burst")
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
    return new JwtAuthenticationToken(jwt, List.of(), "burst");
  }

  @Test
  void aBurstOfFirstRequestsCreatesOneUserWithOneAccountQuickly() throws Exception {
    String subject = "kc-burst-" + System.nanoTime();
    JwtAuthenticationToken auth = token(subject);
    ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
    try {
      List<Callable<Account>> calls =
          IntStream.range(0, REQUESTS)
              .<Callable<Account>>mapToObj(i -> () -> userService.getCurrentAccountOfUser(auth))
              .toList();
      long started = System.nanoTime();
      List<Future<Account>> results = pool.invokeAll(calls, 10, TimeUnit.SECONDS);
      long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started);

      assertThat(seconds).isLessThan(5);
      assertThat(results)
          .allSatisfy(result -> assertThat(result.get().getName()).isEqualTo("Personal"));
      assertThat(results.stream().map(this::id).distinct()).hasSize(1);
    } finally {
      pool.shutdownNow();
    }
    assertThat(count("select count(*) from users where keycloak_id = ?", subject)).isOne();
    assertThat(
            count(
                "select count(*) from accounts a join users u on u.id = a.owner_id"
                    + " where u.keycloak_id = ?",
                subject))
        .isOne();
    assertThat(
            count(
                "select count(*) from categories c join accounts a on a.id = c.account_id"
                    + " join users u on u.id = a.owner_id where u.keycloak_id = ?",
                subject))
        .isEqualTo(15);
  }

  @Test
  void resolvingAKnownUserConsumesNoUserId() {
    JwtAuthenticationToken auth = token("kc-known-" + System.nanoTime());
    userService.getUser(auth);
    long before = lastUserId();

    for (int i = 0; i < 5; i++) {
      userService.getUser(auth);
    }

    assertThat(lastUserId()).isEqualTo(before);
  }

  private long lastUserId() {
    return jdbc.queryForObject("select last_value from users_seq", Long.class);
  }

  private Long id(Future<Account> result) {
    try {
      return result.get().getId();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private int count(String sql, String subject) {
    return jdbc.queryForObject(sql, Integer.class, subject);
  }
}
