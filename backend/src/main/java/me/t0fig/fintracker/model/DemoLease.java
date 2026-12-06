package me.t0fig.fintracker.model;

import java.time.Instant;

public record DemoLease(
    String username, String keycloakId, String sessionId, Instant expiresAt, boolean seeded) {

  public boolean activeAt(Instant now) {
    return expiresAt != null && expiresAt.isAfter(now);
  }

  public boolean heldBy(String subject, String session) {
    return sessionId != null && sessionId.equals(session) && subject.equals(keycloakId);
  }
}
