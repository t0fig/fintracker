package me.t0fig.fintracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

class OpenApiSnapshotIT extends AbstractPostgresIT {

  private static final Path SNAPSHOT = Path.of("openapi.json");
  private static final ObjectMapper JSON =
      JsonMapper.builder().enable(SerializationFeature.INDENT_OUTPUT).build();

  @Autowired private MockMvc mockMvc;

  @Test
  void theServedContractMatchesTheCommittedSnapshot() throws Exception {
    String served =
        mockMvc
            .perform(get("/v3/api-docs").with(jwt()))
            .andReturn()
            .getResponse()
            .getContentAsString(StandardCharsets.UTF_8);
    JsonNode document = JSON.readTree(served);
    String rendered = JSON.writeValueAsString(document) + "\n";

    if (Boolean.getBoolean("fintracker.updateOpenApi")) {
      Files.writeString(SNAPSHOT, rendered);
    }

    assertThat(Files.readString(SNAPSHOT))
        .as("backend/openapi.json is stale; rerun with -PupdateOpenApi and commit it")
        .isEqualTo(rendered);
  }

  @Test
  void theTransactionListDocumentsItsPagingHeadersAndItsBody() throws Exception {
    JsonNode ok =
        JSON.readTree(
                mockMvc
                    .perform(get("/v3/api-docs").with(jwt()))
                    .andReturn()
                    .getResponse()
                    .getContentAsString(StandardCharsets.UTF_8))
            .path("paths")
            .path("/api/v1/accounts/{accountId}/transactions")
            .path("get")
            .path("responses")
            .path("200");

    assertThat(ok.path("headers").has("X-Total-Count")).as("X-Total-Count").isTrue();
    assertThat(ok.path("headers").has("X-Next-Cursor")).as("X-Next-Cursor").isTrue();
    assertThat(
            ok.path("content")
                .path("application/json")
                .path("schema")
                .path("items")
                .path("$ref")
                .asString())
        .isEqualTo("#/components/schemas/TransactionDTO");
  }
}
