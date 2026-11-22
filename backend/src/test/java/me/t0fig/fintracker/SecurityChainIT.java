package me.t0fig.fintracker;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oidc.starter.synchronised.resourceserver.JwtAbstractAuthenticationTokenConverter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;

// Full context: the real SecurityConfig, the spring-addons filter chain and its
// JWT converter. Controller tests use spring-security-test's jwt(), which builds
// the authentication itself and never runs this converter.
@AutoConfigureMockMvc
class SecurityChainIT extends AbstractPostgresIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private JwtAbstractAuthenticationTokenConverter converter;

  @Value("${ISSUER}")
  private String issuer;

  private Jwt token(String subject, String preferredUsername) {
    return Jwt.withTokenValue("not-validated-here")
        .header("alg", "RS256")
        .issuer(issuer)
        .subject(subject)
        .claim("preferred_username", preferredUsername)
        .claim("realm_access", Map.of("roles", List.of("default-roles-fintracker")))
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(300))
        .build();
  }

  @Test
  void anAnonymousRequestIsRejectedByTheRealChain() throws Exception {
    mockMvc.perform(get("/api/v1/user")).andExpect(status().isUnauthorized());
  }

  // The authorization model: any authenticated user may call the API, and data
  // scoping is the services' job. So every endpoint must reject anonymous calls.
  @Test
  void everyApiEndpointRejectsAnonymousCalls() throws Exception {
    var endpoints =
        java.util.List.of(
            get("/api/v1/user"),
            get("/api/v1/user/current-account"),
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                "/api/v1/user/current-account"),
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                "/api/v1/user"),
            get("/api/v1/accounts"),
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/api/v1/accounts"),
            get("/api/v1/tags"),
            get("/api/v1/transactions"),
            get("/api/v1/transactions/1"),
            get("/api/v1/transactions/balance"),
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/api/v1/transactions"),
            get("/api/v1/repetitions"),
            get("/api/v1/report"),
            get("/api/v1/csv"),
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/api/v1/csv"));
    for (var endpoint : endpoints) {
      mockMvc.perform(endpoint).andExpect(status().isUnauthorized());
    }
  }

  @Test
  void theUsernameComesFromThePreferredUsernameClaim() throws Exception {
    var auth = converter.convert(token("kc-chain-1", "chain-jane"));

    mockMvc
        .perform(get("/api/v1/user").with(authentication(auth)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("chain-jane"));
  }

  @Test
  void realmRolesBecomeAuthorities() {
    var auth = converter.convert(token("kc-chain-2", "chain-joe"));

    org.assertj.core.api.Assertions.assertThat(auth.getAuthorities())
        .extracting(Object::toString)
        .contains("default-roles-fintracker");
  }
}
