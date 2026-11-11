package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record UserDTO(
    String username,
    @JsonProperty("current_account") String currentAccountName,
    @JsonProperty("exp") Instant sessionExpiryTime) {}
