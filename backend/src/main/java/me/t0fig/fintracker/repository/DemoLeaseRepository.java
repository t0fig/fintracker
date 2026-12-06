package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Tables.DEMO_LEASES;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.jooq.tables.records.DemoLeasesRecord;
import me.t0fig.fintracker.model.DemoLease;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class DemoLeaseRepository {

  private final DSLContext db;

  public DemoLeaseRepository(DSLContext db) {
    this.db = db;
  }

  public void ensureSeats(List<String> usernames) {
    var insert = db.insertInto(DEMO_LEASES, DEMO_LEASES.USERNAME);
    for (String username : usernames) {
      insert = insert.values(username);
    }
    insert.onConflictDoNothing().execute();
  }

  public Optional<DemoLease> lockFree(List<String> usernames, Instant now) {
    return db.selectFrom(DEMO_LEASES)
        .where(DEMO_LEASES.USERNAME.in(usernames))
        .and(DEMO_LEASES.EXPIRES_AT.isNull().or(DEMO_LEASES.EXPIRES_AT.le(at(now))))
        .orderBy(DEMO_LEASES.EXPIRES_AT.asc().nullsFirst(), DEMO_LEASES.USERNAME)
        .limit(1)
        .forUpdate()
        .skipLocked()
        .fetchOptional(DemoLeaseRepository::toLease);
  }

  public Optional<DemoLease> find(String username) {
    return db.selectFrom(DEMO_LEASES)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .fetchOptional(DemoLeaseRepository::toLease);
  }

  public Optional<DemoLease> lock(String username) {
    return db.selectFrom(DEMO_LEASES)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .forUpdate()
        .fetchOptional(DemoLeaseRepository::toLease);
  }

  public List<String> expiredHeld(Instant now) {
    return db.select(DEMO_LEASES.USERNAME)
        .from(DEMO_LEASES)
        .where(DEMO_LEASES.EXPIRES_AT.le(at(now)))
        .and(DEMO_LEASES.KEYCLOAK_ID.isNotNull())
        .fetch(DEMO_LEASES.USERNAME);
  }

  public void start(String username, Instant now, Instant expiresAt) {
    db.update(DEMO_LEASES)
        .set(DEMO_LEASES.STARTED_AT, at(now))
        .set(DEMO_LEASES.EXPIRES_AT, at(expiresAt))
        .setNull(DEMO_LEASES.KEYCLOAK_ID)
        .setNull(DEMO_LEASES.SESSION_ID)
        .set(DEMO_LEASES.SEEDED, false)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .execute();
  }

  public void bind(String username, String keycloakId, String sessionId) {
    db.update(DEMO_LEASES)
        .set(DEMO_LEASES.KEYCLOAK_ID, keycloakId)
        .set(DEMO_LEASES.SESSION_ID, sessionId)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .execute();
  }

  public void markSeeded(String username) {
    db.update(DEMO_LEASES)
        .set(DEMO_LEASES.SEEDED, true)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .execute();
  }

  public void end(String username, Instant now) {
    db.update(DEMO_LEASES)
        .set(DEMO_LEASES.EXPIRES_AT, at(now))
        .setNull(DEMO_LEASES.KEYCLOAK_ID)
        .setNull(DEMO_LEASES.SESSION_ID)
        .set(DEMO_LEASES.SEEDED, false)
        .where(DEMO_LEASES.USERNAME.eq(username))
        .execute();
  }

  private static OffsetDateTime at(Instant instant) {
    return instant.atOffset(ZoneOffset.UTC);
  }

  private static DemoLease toLease(DemoLeasesRecord record) {
    return new DemoLease(
        record.getUsername(),
        record.getKeycloakId(),
        record.getSessionId(),
        record.getExpiresAt() == null ? null : record.getExpiresAt().toInstant(),
        record.getSeeded());
  }
}
