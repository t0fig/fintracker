package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record UserDTO(
    String username,
    @JsonProperty("current_account") @Schema(types = {"string", "null"}) String currentAccountName,
    @JsonProperty("exp") Instant sessionExpiryTime) {}
