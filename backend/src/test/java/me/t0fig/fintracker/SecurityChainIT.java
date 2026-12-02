package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oidc.starter.synchronised.resourceserver.JwtAbstractAuthenticationTokenConverter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthEndpointGroups;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

// Full context, so the spring-addons chain and JWT converter run. Controller
// tests' jwt() bypasses the converter.
class SecurityChainIT extends AbstractPostgresIT {

  @Autowired private MockMvc mockMvc;
  @Autowired private JwtAbstractAuthenticationTokenConverter converter;
  @Autowired private HealthEndpointGroups healthGroups;

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping handlerMapping;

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

  @TestFactory
  Stream<DynamicTest> everyApiEndpointRejectsAnonymousCalls() {
    List<Endpoint> endpoints =
        handlerMapping.getHandlerMethods().keySet().stream()
            .flatMap(info ->
                info.getPatternValues().stream()
                    .filter(pattern -> pattern.startsWith("/api/"))
                    .flatMap(pattern ->
                        info.getMethodsCondition().getMethods().stream()
                            .map(method ->
                                new Endpoint(
                                    HttpMethod.valueOf(method.name()),
                                    pattern.replaceAll("\\{[^}]+}", "1")))))
            .sorted()
            .toList();
    assertThat(endpoints).hasSizeGreaterThan(25);
    return endpoints.stream()
        .map(endpoint ->
            DynamicTest.dynamicTest(
                endpoint.toString(),
                () ->
                    mockMvc
                        .perform(request(endpoint.method(), endpoint.path()))
                        .andExpect(status().isUnauthorized())));
  }

  @Test
  void healthProbesAnswerAnonymousCallersWithOnlyTheStatus() throws Exception {
    for (String probe : List.of("liveness", "readiness")) {
      mockMvc
          .perform(get("/actuator/health/" + probe))
          .andExpect(status().isOk())
          .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
    }
  }

  @Test
  void onlyReadinessWaitsForTheDatabase() {
    assertThat(healthGroups.get("readiness").isMember("db")).isTrue();
    assertThat(healthGroups.get("liveness").isMember("db")).isFalse();
  }

  @Test
  void noOtherActuatorEndpointIsReachable() throws Exception {
    var auth = converter.convert(token("kc-chain-3", "chain-actuator"));

    for (String endpoint : List.of("env", "beans", "configprops", "mappings", "heapdump")) {
      String path = "/actuator/" + endpoint;
      mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
      mockMvc.perform(get(path).with(authentication(auth))).andExpect(status().isNotFound());
    }
    mockMvc.perform(get("/api/v1/user")).andExpect(status().isUnauthorized());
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
  void anotherUsersAccountIsNotFoundOnEveryScopedEndpoint() throws Exception {
    var owner = converter.convert(token("kc-chain-owner", "chain-owner"));
    var stranger = converter.convert(token("kc-chain-stranger", "chain-stranger"));
    String body =
        mockMvc
            .perform(get("/api/v1/user/current-account").with(authentication(owner)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long accountId = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

    for (String path : List.of("transactions", "categories", "tags", "repetitions")) {
      String url = "/api/v1/accounts/" + accountId + "/" + path;
      mockMvc.perform(get(url).with(authentication(owner))).andExpect(status().isOk());
      mockMvc
          .perform(get(url).with(authentication(stranger)))
          .andExpect(status().isNotFound())
          .andExpect(jsonPath("$.detail").value("Account with id " + accountId + " not found!"));
    }
    mockMvc
        .perform(get("/api/v1/accounts/abc/tags").with(authentication(owner)))
        .andExpect(status().isNotFound());
  }

  @Test
  void realmRolesBecomeAuthorities() {
    var auth = converter.convert(token("kc-chain-2", "chain-joe"));

    assertThat(auth.getAuthorities())
        .extracting(Object::toString)
        .contains("default-roles-fintracker");
  }

  private record Endpoint(HttpMethod method, String path) implements Comparable<Endpoint> {

    @Override
    public int compareTo(Endpoint other) {
      return toString().compareTo(other.toString());
    }

    @Override
    public String toString() {
      return method + " " + path;
    }
  }
}
