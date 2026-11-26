package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;

// The one case MockMvc cannot show: a real servlet container answering 401.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ForeignIssuerOverHttpIT extends AbstractPostgresIT {

  @LocalServerPort private int port;

  @Test
  void aTokenFromAnotherIssuerIsUnauthorized() throws Exception {
    String token =
        TokenValidationIT.sign(
            SIGNING_KEY, claims -> claims.issuer(TokenValidationIT.FOREIGN_ISSUER));

    HttpStatusCode status =
        RestClient.create("http://localhost:" + port)
            .get()
            .uri("/api/v1/user")
            .header("Authorization", "Bearer " + token)
            .exchange((request, response) -> response.getStatusCode());

    assertThat(status.value()).isEqualTo(401);
  }
}
