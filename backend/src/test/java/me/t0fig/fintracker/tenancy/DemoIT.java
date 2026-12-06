package me.t0fig.fintracker.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oidc.starter.synchronised.resourceserver.JwtAbstractAuthenticationTokenConverter;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.DemoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class DemoIT extends AbstractPostgresIT {

  private static final String ZONE = "{\"time_zone\":\"Europe/Berlin\"}";

  @Autowired private MockMvc mockMvc;
  @Autowired private JwtAbstractAuthenticationTokenConverter converter;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private UserRepository userRepository;
  @Autowired private DemoService demoService;

  @Value("${ISSUER}")
  private String issuer;

  @BeforeEach
  void freeEverySeat() {
    jdbc.update("delete from demo_leases");
    for (int n = 1; n <= 3; n++) {
      userRepository
          .findByKeycloakId(subject(n))
          .ifPresent(user -> userRepository.deleteById(user.getId()));
    }
  }

  @Test
  void aClaimTakesAFreeSeatAndWipesWhatThePreviousVisitorLeft() throws Exception {
    assertThat(claim()).isEqualTo("demo-01");
    start(1, "visitor-a").andExpect(status().isNoContent());
    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isOk());
    assertThat(userRepository.findByKeycloakId(subject(1))).isPresent();
    assertThat(claim()).isEqualTo("demo-02");
    assertThat(claim()).isEqualTo("demo-03");

    expire("demo-01");

    assertThat(claim()).isEqualTo("demo-01");
    assertThat(userRepository.findByKeycloakId(subject(1))).isEmpty();
    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isUnauthorized());
  }

  @Test
  void noFreeSeatIsAServiceUnavailableWithRetryAfter() throws Exception {
    claim();
    claim();
    claim();

    call(post("/api/v1/demo/leases"), broker())
        .andExpect(status().isServiceUnavailable())
        .andExpect(header().string("Retry-After", "300"))
        .andExpect(jsonPath("$.detail").value("Every demo seat is in use!"));
  }

  @Test
  void theBrokerReachesOnlyTheLeaseEndpointsAndOnlyItDoes() throws Exception {
    call(get("/api/v1/user"), broker()).andExpect(status().isForbidden());
    call(get("/api/v1/user/current-account"), broker()).andExpect(status().isForbidden());
    call(
            put("/api/v1/demo/session").contentType(MediaType.APPLICATION_JSON).content(ZONE),
            broker())
        .andExpect(status().isForbidden());

    Authentication regular = token("kc-demo-it-regular", "demo-it-regular", "s-1", "user");
    call(post("/api/v1/demo/leases"), regular).andExpect(status().isForbidden());
    call(delete("/api/v1/demo/leases/demo-01"), regular).andExpect(status().isForbidden());
    call(put("/api/v1/demo/session").contentType(MediaType.APPLICATION_JSON).content(ZONE), regular)
        .andExpect(status().isForbidden());
    call(post("/api/v1/demo/leases"), visitor(1, "visitor-a")).andExpect(status().isForbidden());
  }

  @Test
  void aDemoTokenNeedsAnActiveLeaseBoundToItsSession() throws Exception {
    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isUnauthorized());
    start(1, "visitor-a").andExpect(status().isUnauthorized());

    claim();
    call(get("/api/v1/user"), visitor(1, "visitor-a"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("The demo has ended!"));
    start(1, "visitor-a").andExpect(status().isNoContent());

    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isOk());
    call(get("/api/v1/user"), visitor(1, "visitor-b")).andExpect(status().isUnauthorized());
    start(1, "visitor-b").andExpect(status().isUnauthorized());

    expire("demo-01");

    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isUnauthorized());
  }

  @Test
  void startingSeedsTheAccountOnceInTheVisitorsZone() throws Exception {
    claim();
    start(1, "visitor-a").andExpect(status().isNoContent());
    start(1, "visitor-a").andExpect(status().isNoContent());

    User user = userRepository.findByKeycloakId(subject(1)).orElseThrow();
    assertThat(user.getTimeZone()).isEqualTo("Europe/Berlin");
    Long account = user.getCurrentAccount().getId();
    Integer rows =
        jdbc.queryForObject(
            "select count(*) from transactions where account_id = ?", Integer.class, account);
    Integer limits =
        jdbc.queryForObject(
            "select count(*) from categories where account_id = ? and monthly_limit is not null",
            Integer.class,
            account);
    Integer recurring =
        jdbc.queryForObject(
            "select count(*) from repetitions where account_id = ?", Integer.class, account);
    assertThat(rows).isGreaterThan(250);
    assertThat(limits).isEqualTo(4);
    assertThat(recurring).isEqualTo(8);
    BigDecimal net =
        jdbc.queryForObject(
            "select coalesce(sum(case when type = 'INCOME' then amount else -amount end), 0)"
                + " from transactions where account_id = ?"
                + " and date >= date_trunc('month', (now() at time zone 'Europe/Berlin'))::date",
            BigDecimal.class,
            account);
    assertThat(net).as("this month's net").isPositive();
  }

  @Test
  void endingDeletesTheDemoAccountAndFreesTheSeat() throws Exception {
    claim();
    start(1, "visitor-a").andExpect(status().isNoContent());

    call(delete("/api/v1/demo/session"), visitor(1, "visitor-a")).andExpect(status().isNoContent());

    assertThat(userRepository.findByKeycloakId(subject(1))).isEmpty();
    call(get("/api/v1/user"), visitor(1, "visitor-a")).andExpect(status().isUnauthorized());
    assertThat(List.of(claim(), claim(), claim())).containsExactly("demo-02", "demo-03", "demo-01");
  }

  @Test
  void theBrokerFreesOnlyASeatThatNobodyHasStarted() throws Exception {
    claim();
    claim();
    start(2, "visitor-b").andExpect(status().isNoContent());

    call(delete("/api/v1/demo/leases/demo-01"), broker()).andExpect(status().isNoContent());
    call(delete("/api/v1/demo/leases/demo-02"), broker()).andExpect(status().isNoContent());

    call(get("/api/v1/user"), visitor(2, "visitor-b")).andExpect(status().isOk());
    assertThat(List.of(claim(), claim())).containsExactly("demo-03", "demo-01");
    call(post("/api/v1/demo/leases"), broker()).andExpect(status().isServiceUnavailable());
  }

  @Test
  void theSweepDeletesExpiredDemosAndNeverAUserOutsideItsSeat() throws Exception {
    claim();
    start(1, "visitor-a").andExpect(status().isNoContent());
    User real = userRepository.save(new User("demo-it-real", "kc-demo-it-real"));
    jdbc.update(
        "update demo_leases set keycloak_id = ?, session_id = 'stolen',"
            + " expires_at = now() - interval '1 minute' where username = 'demo-02'",
        real.getKeycloakId());
    expire("demo-01");

    demoService.sweep();

    assertThat(userRepository.findByKeycloakId(subject(1))).isEmpty();
    assertThat(userRepository.findByKeycloakId(real.getKeycloakId())).isPresent();
    userRepository.deleteById(real.getId());
  }

  private String claim() throws Exception {
    String body =
        call(post("/api/v1/demo/leases"), broker())
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.expires_at").isNotEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return body.replaceAll(".*\"username\":\"([^\"]+)\".*", "$1");
  }

  private ResultActions start(int seat, String session) throws Exception {
    return call(
        put("/api/v1/demo/session").contentType(MediaType.APPLICATION_JSON).content(ZONE),
        visitor(seat, session));
  }

  private void expire(String username) {
    jdbc.update(
        "update demo_leases set expires_at = now() - interval '1 minute' where username = ?",
        username);
  }

  private ResultActions call(MockHttpServletRequestBuilder request, Authentication auth)
      throws Exception {
    return mockMvc.perform(request.with(authentication(auth)));
  }

  private Authentication broker() {
    return token("kc-demo-it-broker", "service-account-fintracker-demo", null, "demo-broker");
  }

  private Authentication visitor(int seat, String session) {
    return token(subject(seat), String.format("demo-%02d", seat), session, "demo");
  }

  private static String subject(int seat) {
    return "kc-demo-it-seat-" + seat;
  }

  private Authentication token(String subject, String username, String session, String role) {
    Jwt.Builder jwt =
        Jwt.withTokenValue("not-validated-here")
            .header("alg", "RS256")
            .issuer(issuer)
            .subject(subject)
            .claim("preferred_username", username)
            .claim("realm_access", Map.of("roles", List.of(role)))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300));
    if (session != null) {
      jwt.claim("sid", session);
    }
    return converter.convert(jwt.build());
  }
}
