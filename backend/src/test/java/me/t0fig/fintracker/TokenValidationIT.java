package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oidc.starter.properties.NotAConfiguredOpenidProviderException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

// Real signed tokens through the real decoder: the only test where issuer,
// signature, expiry and audience are checked. The JWKS is served from a local
// HTTP server, standing in for Keycloak's certs endpoint.
@AutoConfigureMockMvc
class TokenValidationIT extends AbstractPostgresIT {

  private static final String ISSUER = "https://localhost/auth/realms/fintracker";
  private static final String AUDIENCE = "fintracker-api";
  private static final RSAKey KEY = generateKey("trusted");
  private static final RSAKey FOREIGN_KEY = generateKey("trusted");
  private static final HttpServer JWKS = serve(new JWKSet(KEY.toPublicJWK()).toString());

  @DynamicPropertySource
  static void jwks(DynamicPropertyRegistry registry) {
    registry.add("JWK_SET_URI", () -> "http://localhost:" + JWKS.getAddress().getPort() + "/certs");
  }

  @Autowired private MockMvc mockMvc;

  @Test
  void aValidTokenIsAccepted() throws Exception {
    call(sign(KEY, claims -> claims)).andExpect(status().isOk());
  }

  @Test
  void aTokenForAnotherAudienceIsRejected() throws Exception {
    call(sign(KEY, claims -> claims.audience("account"))).andExpect(status().isUnauthorized());
  }

  @Test
  void aTokenWithoutAudienceIsRejected() throws Exception {
    call(sign(KEY, claims -> claims.audience(List.of()))).andExpect(status().isUnauthorized());
  }

  // spring-addons rejects an unknown issuer by throwing before any decoder runs.
  // A real container maps it to 401, which MockMvc does not do, so the test
  // asserts the rejection itself.
  @Test
  void aTokenFromAnotherIssuerIsRejected() {
    assertThatThrownBy(
            () ->
                call(
                    sign(KEY, claims -> claims.issuer("https://evil.test/auth/realms/fintracker"))))
        .isInstanceOf(NotAConfiguredOpenidProviderException.class);
  }

  @Test
  void anExpiredTokenIsRejected() throws Exception {
    call(sign(KEY, claims -> claims.expirationTime(Date.from(Instant.now().minusSeconds(120)))))
        .andExpect(status().isUnauthorized());
  }

  // Same key id, different key: the signature check, not a kid lookup, rejects it.
  @Test
  void aTokenSignedByAnotherKeyIsRejected() throws Exception {
    call(sign(FOREIGN_KEY, claims -> claims)).andExpect(status().isUnauthorized());
  }

  private org.springframework.test.web.servlet.ResultActions call(String token) throws Exception {
    return mockMvc.perform(get("/api/v1/user").header("Authorization", "Bearer " + token));
  }

  private static String sign(RSAKey key, UnaryOperator<JWTClaimsSet.Builder> adjust)
      throws Exception {
    var now = Instant.now();
    var claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(AUDIENCE)
            .subject("99999999-2222-4333-8444-555555555555")
            .claim("preferred_username", "token-validation")
            .claim("realm_access", Map.of("roles", List.of("default-roles-fintracker")))
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(300)));
    var jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(key.getKeyID())
                .type(JOSEObjectType.JWT)
                .build(),
            adjust.apply(claims).build());
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }

  private static RSAKey generateKey(String keyId) {
    try {
      return new RSAKeyGenerator(2048).keyID(keyId).generate();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private static HttpServer serve(String body) {
    try {
      var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
      var bytes = body.getBytes(StandardCharsets.UTF_8);
      server.createContext(
          "/certs",
          exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
          });
      server.start();
      return server;
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
