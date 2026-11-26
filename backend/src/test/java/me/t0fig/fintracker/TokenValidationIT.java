package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.c4_soft.springaddons.security.oidc.starter.properties.NotAConfiguredOpenidProviderException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Real signed tokens through the real decoder; the base class's local server
// stands in for Keycloak's JWKS endpoint.
class TokenValidationIT extends AbstractPostgresIT {

  static final String ISSUER = "https://localhost/auth/realms/fintracker";
  static final String FOREIGN_ISSUER = "https://evil.test/auth/realms/fintracker";
  private static final String AUDIENCE = "fintracker-api";

  @Autowired private MockMvc mockMvc;

  @Test
  void aValidTokenIsAccepted() throws Exception {
    call(sign(SIGNING_KEY, claims -> claims)).andExpect(status().isOk());
  }

  @Test
  void aTokenForAnotherAudienceIsRejected() throws Exception {
    call(sign(SIGNING_KEY, claims -> claims.audience("account")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void aTokenWithoutAudienceIsRejected() throws Exception {
    call(sign(SIGNING_KEY, claims -> claims.audience(List.of())))
        .andExpect(status().isUnauthorized());
  }

  // spring-addons throws for an unknown issuer before any decoder runs, and
  // MockMvc does not map that to a status. ForeignIssuerOverHttpIT checks the 401.
  @Test
  void aTokenFromAnotherIssuerIsRejected() {
    assertThatThrownBy(() -> call(sign(SIGNING_KEY, claims -> claims.issuer(FOREIGN_ISSUER))))
        .isInstanceOf(NotAConfiguredOpenidProviderException.class);
  }

  @Test
  void anExpiredTokenIsRejected() throws Exception {
    call(sign(
            SIGNING_KEY,
            claims -> claims.expirationTime(Date.from(Instant.now().minusSeconds(120)))))
        .andExpect(status().isUnauthorized());
  }

  // Same key id, different key: the signature check, not a kid lookup, rejects it.
  @Test
  void aTokenSignedByAnotherKeyIsRejected() throws Exception {
    RSAKey foreignKey = new RSAKeyGenerator(2048).keyID(SIGNING_KEY.getKeyID()).generate();

    call(sign(foreignKey, claims -> claims)).andExpect(status().isUnauthorized());
  }

  private ResultActions call(String token) throws Exception {
    return mockMvc.perform(get("/api/v1/user").header("Authorization", "Bearer " + token));
  }

  static String sign(RSAKey key, UnaryOperator<JWTClaimsSet.Builder> adjust) throws Exception {
    Instant now = Instant.now();
    JWTClaimsSet.Builder claims =
        new JWTClaimsSet.Builder()
            .issuer(ISSUER)
            .audience(AUDIENCE)
            .subject("99999999-2222-4333-8444-555555555555")
            .claim("preferred_username", "token-validation")
            .claim("realm_access", Map.of("roles", List.of("default-roles-fintracker")))
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plusSeconds(300)));
    SignedJWT jwt =
        new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(key.getKeyID())
                .type(JOSEObjectType.JWT)
                .build(),
            adjust.apply(claims).build());
    jwt.sign(new RSASSASigner(key));
    return jwt.serialize();
  }
}
