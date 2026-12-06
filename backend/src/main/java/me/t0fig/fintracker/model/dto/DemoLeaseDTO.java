package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record DemoLeaseDTO(String username, @JsonProperty("expires_at") Instant expiresAt) {}
