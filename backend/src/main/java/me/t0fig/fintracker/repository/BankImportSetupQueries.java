package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Tables.BANK_IMPORT_SETUPS;
import static org.jooq.impl.DSL.currentOffsetDateTime;

import java.util.Collection;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class BankImportSetupQueries {

  private final DSLContext db;
  private final JsonMapper json;

  public BankImportSetupQueries(DSLContext db, JsonMapper json) {
    this.db = db;
    this.json = json;
  }

  public void save(Account account, String layout, BankMapping mapping) {
    JSONB value = JSONB.valueOf(json.writeValueAsString(mapping));
    db.insertInto(
            BANK_IMPORT_SETUPS,
            BANK_IMPORT_SETUPS.ACCOUNT_ID,
            BANK_IMPORT_SETUPS.LAYOUT,
            BANK_IMPORT_SETUPS.MAPPING)
        .values(account.getId(), layout, value)
        .onConflict(BANK_IMPORT_SETUPS.ACCOUNT_ID, BANK_IMPORT_SETUPS.LAYOUT)
        .doUpdate()
        .set(BANK_IMPORT_SETUPS.MAPPING, value)
        .set(BANK_IMPORT_SETUPS.UPDATED_AT, currentOffsetDateTime())
        .execute();
  }

  public Optional<BankImportSetup> newest(Account account, Collection<String> layouts) {
    return db.select(BANK_IMPORT_SETUPS.LAYOUT, BANK_IMPORT_SETUPS.MAPPING)
        .from(BANK_IMPORT_SETUPS)
        .where(BANK_IMPORT_SETUPS.ACCOUNT_ID.eq(account.getId()))
        .and(BANK_IMPORT_SETUPS.LAYOUT.in(layouts))
        .orderBy(BANK_IMPORT_SETUPS.UPDATED_AT.desc(), BANK_IMPORT_SETUPS.LAYOUT)
        .limit(1)
        .fetchOptional(record ->
            new BankImportSetup(
                record.value1(), json.readValue(record.value2().data(), BankMapping.class)));
  }
}
