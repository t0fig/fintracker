package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.TAGS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.REPETITION_TAGS;
import static me.t0fig.fintracker.jooq.Tables.TAGS;
import static me.t0fig.fintracker.jooq.Tables.TAG_TRANSACTION;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.val;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.TagUses;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record2;
import org.springframework.stereotype.Repository;

@Repository
public class TagQueries {

  private final DSLContext db;

  public TagQueries(DSLContext db) {
    this.db = db;
  }

  public List<Tag> all(Account account) {
    return db.select(TAGS.ID, TAGS.NAME)
        .from(TAGS)
        .where(TAGS.ACCOUNT_ID.eq(account.getId()))
        .orderBy(TAGS.ID)
        .fetch(TagQueries::toTag);
  }

  public Optional<Tag> byId(Long id, Account account) {
    return db.select(TAGS.ID, TAGS.NAME)
        .from(TAGS)
        .where(TAGS.ID.eq(id))
        .and(TAGS.ACCOUNT_ID.eq(account.getId()))
        .fetchOptional(TagQueries::toTag);
  }

  public Optional<Tag> byName(String name, Account account) {
    return db.select(TAGS.ID, TAGS.NAME)
        .from(TAGS)
        .where(TAGS.NAME.eq(name))
        .and(TAGS.ACCOUNT_ID.eq(account.getId()))
        .fetchOptional(TagQueries::toTag);
  }

  public Map<Long, TagUses> useCounts(Account account) {
    Field<Long> transactions =
        selectCount()
            .from(TAG_TRANSACTION)
            .where(TAG_TRANSACTION.TAG_ID.eq(TAGS.ID))
            .<Long>asField()
            .cast(Long.class);
    Field<Long> repetitions =
        selectCount()
            .from(REPETITION_TAGS)
            .where(REPETITION_TAGS.TAG_ID.eq(TAGS.ID))
            .<Long>asField()
            .cast(Long.class);
    return db.select(TAGS.ID, transactions, repetitions)
        .from(TAGS)
        .where(TAGS.ACCOUNT_ID.eq(account.getId()))
        .fetchMap(TAGS.ID, record -> new TagUses(record.value2(), record.value3()));
  }

  public Long insert(String name, Account account) {
    return db.insertInto(TAGS, TAGS.ID, TAGS.NAME, TAGS.ACCOUNT_ID)
        .values(TAGS_SEQ.nextval(), val(name), val(account.getId()))
        .returning(TAGS.ID)
        .fetchSingle(TAGS.ID);
  }

  public void rename(Long id, String name) {
    db.update(TAGS).set(TAGS.NAME, name).where(TAGS.ID.eq(id)).execute();
  }

  public void moveTransactions(Long from, Long to) {
    db.insertInto(TAG_TRANSACTION, TAG_TRANSACTION.TAG_ID, TAG_TRANSACTION.TRANSACTION_ID)
        .select(
            select(val(to), TAG_TRANSACTION.TRANSACTION_ID)
                .from(TAG_TRANSACTION)
                .where(TAG_TRANSACTION.TAG_ID.eq(from)))
        .onConflictDoNothing()
        .execute();
    db.insertInto(REPETITION_TAGS, REPETITION_TAGS.TAG_ID, REPETITION_TAGS.REPETITION_ID)
        .select(
            select(val(to), REPETITION_TAGS.REPETITION_ID)
                .from(REPETITION_TAGS)
                .where(REPETITION_TAGS.TAG_ID.eq(from)))
        .onConflictDoNothing()
        .execute();
  }

  public void delete(Long id) {
    db.deleteFrom(TAG_TRANSACTION).where(TAG_TRANSACTION.TAG_ID.eq(id)).execute();
    db.deleteFrom(REPETITION_TAGS).where(REPETITION_TAGS.TAG_ID.eq(id)).execute();
    db.deleteFrom(TAGS).where(TAGS.ID.eq(id)).execute();
  }

  public Map<String, Long> resolve(Long accountId, Collection<String> names) {
    if (names.isEmpty()) {
      return Map.of();
    }
    var insert = db.insertInto(TAGS, TAGS.ID, TAGS.NAME, TAGS.ACCOUNT_ID);
    for (String name : names) {
      insert = insert.values(TAGS_SEQ.nextval(), val(name), val(accountId));
    }
    insert.onConflictDoNothing().execute();
    return db.select(TAGS.NAME, TAGS.ID)
        .from(TAGS)
        .where(TAGS.ACCOUNT_ID.eq(accountId))
        .and(TAGS.NAME.in(names))
        .fetchMap(TAGS.NAME, TAGS.ID);
  }

  private static Tag toTag(Record2<Long, String> record) {
    Tag tag = new Tag(record.value2());
    tag.setId(record.value1());
    return tag;
  }
}
