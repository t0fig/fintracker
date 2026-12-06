package me.t0fig.fintracker.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;
import me.t0fig.fintracker.exception.DemoEndedException;
import me.t0fig.fintracker.exception.DemoUnavailableException;
import me.t0fig.fintracker.model.DemoLease;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.DemoLeaseRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DemoService {

  public static final String DEMO_ROLE = "demo";
  public static final String BROKER_ROLE = "demo-broker";

  private final DemoLeaseRepository leases;
  private final UserRepository userRepository;
  private final UserService userService;
  private final DemoSeeder seeder;
  private final Clock clock;
  private final List<String> seats;
  private final Duration leaseLength;

  public DemoService(
      DemoLeaseRepository leases,
      UserRepository userRepository,
      UserService userService,
      DemoSeeder seeder,
      Clock clock,
      @Value("${fintracker.demo.seats:0}") int seats,
      @Value("${fintracker.demo.lease:PT2H}") Duration leaseLength) {
    this.leases = leases;
    this.userRepository = userRepository;
    this.userService = userService;
    this.seeder = seeder;
    this.clock = clock;
    this.seats =
        IntStream.rangeClosed(1, seats).mapToObj(n -> String.format("demo-%02d", n)).toList();
    this.leaseLength = leaseLength;
  }

  public DemoLease claim() {
    if (seats.isEmpty()) {
      throw new DemoUnavailableException("The demo is not enabled!");
    }
    leases.ensureSeats(seats);
    Instant now = clock.instant();
    DemoLease seat =
        leases
            .lockFree(seats, now)
            .orElseThrow(() -> new DemoUnavailableException("Every demo seat is in use!"));
    wipe(seat);
    Instant expiresAt = now.plus(leaseLength).truncatedTo(ChronoUnit.SECONDS);
    leases.start(seat.username(), now, expiresAt);
    return new DemoLease(seat.username(), null, null, expiresAt, false);
  }

  public void release(String username) {
    Instant now = clock.instant();
    leases
        .lock(username)
        .filter(lease -> lease.activeAt(now) && lease.sessionId() == null)
        .ifPresent(lease -> leases.end(username, now));
  }

  @Transactional(readOnly = true)
  public boolean admits(Jwt token, boolean binding) {
    Instant now = clock.instant();
    return leases
        .find(token.getClaimAsString("preferred_username"))
        .filter(lease -> lease.activeAt(now))
        .filter(lease ->
            lease.sessionId() == null
                ? binding
                : lease.heldBy(token.getSubject(), token.getClaimAsString("sid")))
        .isPresent();
  }

  public void start(JwtAuthenticationToken auth, String timeZone) {
    Jwt token = auth.getToken();
    String username = token.getClaimAsString("preferred_username");
    String session = token.getClaimAsString("sid");
    DemoLease lease =
        leases
            .lock(username)
            .filter(found -> found.activeAt(clock.instant()))
            .orElseThrow(DemoEndedException::new);
    if (lease.sessionId() == null) {
      if (session == null) {
        throw new DemoEndedException();
      }
      leases.bind(username, token.getSubject(), session);
    } else if (!lease.heldBy(token.getSubject(), session)) {
      throw new DemoEndedException();
    }
    if (lease.seeded()) {
      return;
    }
    User user = userService.getUser(auth);
    userService.setTimeZone(user, timeZone);
    seeder.seed(user);
    leases.markSeeded(username);
  }

  public void end(JwtAuthenticationToken auth) {
    Jwt token = auth.getToken();
    String username = token.getClaimAsString("preferred_username");
    leases
        .lock(username)
        .filter(lease -> lease.heldBy(token.getSubject(), token.getClaimAsString("sid")))
        .ifPresent(lease -> {
          wipe(lease);
          leases.end(username, clock.instant());
        });
  }

  public void sweep() {
    Instant now = clock.instant();
    for (String username : leases.expiredHeld(now)) {
      leases
          .lock(username)
          .filter(lease -> !lease.activeAt(now) && lease.keycloakId() != null)
          .ifPresent(lease -> {
            wipe(lease);
            leases.end(username, lease.expiresAt());
          });
    }
  }

  private void wipe(DemoLease lease) {
    if (lease.keycloakId() == null) {
      return;
    }
    userRepository
        .findByKeycloakId(lease.keycloakId())
        .filter(user -> user.getUsername().equals(lease.username()))
        .ifPresent(user -> userRepository.deleteById(user.getId()));
  }
}
