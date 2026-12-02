package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.ACCOUNTS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.ACCOUNTS;
import static me.t0fig.fintracker.jooq.Tables.USERS;

import java.util.List;
import java.util.Optional;
import me.t0fig.fintracker.jooq.tables.records.AccountsRecord;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.User;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {

  private final DSLContext db;
  private final CategoryQueries categoryQueries;

  public AccountRepository(DSLContext db, CategoryQueries categoryQueries) {
    this.db = db;
    this.categoryQueries = categoryQueries;
  }

  public List<Account> findAllByOwner(User owner) {
    return db.selectFrom(ACCOUNTS)
        .where(ACCOUNTS.OWNER_ID.eq(owner.getId()))
        .orderBy(ACCOUNTS.ID)
        .fetch(record -> toAccount(record, owner));
  }

  public Optional<Account> findByIdAndOwner(Long id, User owner) {
    return db.selectFrom(ACCOUNTS)
        .where(ACCOUNTS.ID.eq(id))
        .and(ACCOUNTS.OWNER_ID.eq(owner.getId()))
        .fetchOptional(record -> toAccount(record, owner));
  }

  public Optional<Account> findByIdAndOwnerKeycloakId(Long id, String keycloakId) {
    return db.select()
        .from(ACCOUNTS)
        .join(USERS)
        .on(USERS.ID.eq(ACCOUNTS.OWNER_ID))
        .where(ACCOUNTS.ID.eq(id))
        .and(USERS.KEYCLOAK_ID.eq(keycloakId))
        .fetchOptional(
            record -> toAccount(record.into(ACCOUNTS), UserRepository.toUser(record.into(USERS))));
  }

  public Optional<Account> findById(Long id) {
    return db.selectFrom(ACCOUNTS)
        .where(ACCOUNTS.ID.eq(id))
        .fetchOptional(record -> toAccount(record, null));
  }

  public boolean existsByNameAndOwner(String name, User owner) {
    return db.fetchExists(
        ACCOUNTS, ACCOUNTS.NAME.eq(name).and(ACCOUNTS.OWNER_ID.eq(owner.getId())));
  }

  public Long insert(Account account, User owner) {
    Long id =
        db.insertInto(ACCOUNTS)
            .set(ACCOUNTS.ID, ACCOUNTS_SEQ.nextval())
            .set(ACCOUNTS.NAME, account.getName())
            .set(ACCOUNTS.CURRENCY, account.getCurrency())
            .set(ACCOUNTS.OWNER_ID, owner.getId())
            .returning(ACCOUNTS.ID)
            .fetchSingle(ACCOUNTS.ID);
    account.setId(id);
    account.setOwner(owner);
    for (Category category : account.getCategories()) {
      category.setId(categoryQueries.insert(account, category));
    }
    return id;
  }

  public void update(Account account) {
    db.update(ACCOUNTS)
        .set(ACCOUNTS.NAME, account.getName())
        .set(ACCOUNTS.CURRENCY, account.getCurrency())
        .where(ACCOUNTS.ID.eq(account.getId()))
        .execute();
  }

  public void delete(Long id) {
    db.deleteFrom(ACCOUNTS).where(ACCOUNTS.ID.eq(id)).execute();
  }

  static Account toAccount(AccountsRecord record, User owner) {
    Account account = new Account();
    account.setId(record.getId());
    account.setName(record.getName());
    account.setCurrency(record.getCurrency());
    account.setOwner(owner);
    return account;
  }
}
