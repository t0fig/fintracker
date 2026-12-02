package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.USERS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.USERS;

import java.util.Optional;
import me.t0fig.fintracker.jooq.tables.records.UsersRecord;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.User;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

  private final DSLContext db;
  private final AccountRepository accountRepository;

  public UserRepository(DSLContext db, AccountRepository accountRepository) {
    this.db = db;
    this.accountRepository = accountRepository;
  }

  public Optional<User> findByKeycloakId(String keycloakId) {
    return db.selectFrom(USERS).where(USERS.KEYCLOAK_ID.eq(keycloakId)).fetchOptional(this::load);
  }

  public Optional<User> findById(Long id) {
    return db.selectFrom(USERS).where(USERS.ID.eq(id)).fetchOptional(this::load);
  }

  public boolean insertIfAbsent(String username, String keycloakId) {
    return db.insertInto(USERS)
            .set(USERS.ID, USERS_SEQ.nextval())
            .set(USERS.KEYCLOAK_ID, keycloakId)
            .set(USERS.USERNAME, username)
            .onConflict(USERS.KEYCLOAK_ID)
            .doNothing()
            .execute()
        == 1;
  }

  public User save(User user) {
    if (user.getId() == null) {
      user.setId(
          db.insertInto(USERS)
              .set(USERS.ID, USERS_SEQ.nextval())
              .set(USERS.KEYCLOAK_ID, user.getKeycloakId())
              .set(USERS.USERNAME, user.getUsername())
              .set(USERS.TIME_ZONE, user.getTimeZone())
              .returning(USERS.ID)
              .fetchSingle(USERS.ID));
      for (Account account : user.getAccounts()) {
        if (account.getId() == null) {
          accountRepository.insert(account, user);
        }
      }
    }
    db.update(USERS)
        .set(USERS.USERNAME, user.getUsername())
        .set(USERS.TIME_ZONE, user.getTimeZone())
        .set(
            USERS.CURRENT_ACCOUNT_ID,
            user.getCurrentAccount() == null ? null : user.getCurrentAccount().getId())
        .where(USERS.ID.eq(user.getId()))
        .execute();
    return user;
  }

  public void deleteById(Long id) {
    db.update(USERS).setNull(USERS.CURRENT_ACCOUNT_ID).where(USERS.ID.eq(id)).execute();
    db.deleteFrom(USERS).where(USERS.ID.eq(id)).execute();
  }

  private User load(UsersRecord record) {
    User user = toUser(record);
    user.setAccounts(accountRepository.findAllByOwner(user));
    user.setCurrentAccount(
        user.getAccounts().stream()
            .filter(account -> account.getId().equals(record.getCurrentAccountId()))
            .findFirst()
            .orElse(null));
    return user;
  }

  static User toUser(UsersRecord record) {
    User user = new User();
    user.setId(record.getId());
    user.setKeycloakId(record.getKeycloakId());
    user.setUsername(record.getUsername());
    user.setTimeZone(record.getTimeZone());
    return user;
  }
}
