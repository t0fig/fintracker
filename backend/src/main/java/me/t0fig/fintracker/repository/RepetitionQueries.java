package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.REPETITIONS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.ACCOUNTS;
import static me.t0fig.fintracker.jooq.Tables.CATEGORIES;
import static me.t0fig.fintracker.jooq.Tables.REPETITIONS;
import static me.t0fig.fintracker.jooq.Tables.REPETITION_TAGS;
import static me.t0fig.fintracker.jooq.Tables.TAGS;
import static me.t0fig.fintracker.jooq.Tables.USERS;
import static org.jooq.impl.DSL.multiset;
import static org.jooq.impl.DSL.select;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import me.t0fig.fintracker.jooq.tables.records.RepetitionTagsRecord;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.repetition.end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequency;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Record1;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

@Repository
public class RepetitionQueries {

  private static final Field<List<String>> TAG_NAMES =
      multiset(
              select(TAGS.NAME)
                  .from(REPETITION_TAGS)
                  .join(TAGS)
                  .on(TAGS.ID.eq(REPETITION_TAGS.TAG_ID))
                  .where(REPETITION_TAGS.REPETITION_ID.eq(REPETITIONS.ID))
                  .orderBy(TAGS.NAME))
          .convertFrom(tags -> tags.map(Record1::value1));

  private final DSLContext db;

  public RepetitionQueries(DSLContext db) {
    this.db = db;
  }

  public List<Repetition> all(Account account) {
    return fetch(REPETITIONS.ACCOUNT_ID.eq(account.getId()));
  }

  public Optional<Repetition> byId(Long id, Account account) {
    return fetch(REPETITIONS.ID.eq(id).and(REPETITIONS.ACCOUNT_ID.eq(account.getId()))).stream()
        .findFirst();
  }

  public Optional<Repetition> byId(Long id) {
    return fetch(REPETITIONS.ID.eq(id)).stream().findFirst();
  }

  public List<Long> allIds() {
    return db.select(REPETITIONS.ID)
        .from(REPETITIONS)
        .orderBy(REPETITIONS.ID)
        .fetch(REPETITIONS.ID);
  }

  public Long insert(Repetition repetition, Map<String, Long> tagIds) {
    RecurringTemplate template = repetition.getTemplate();
    Long id =
        db.insertInto(REPETITIONS)
            .set(REPETITIONS.ID, REPETITIONS_SEQ.nextval())
            .set(REPETITIONS.ACCOUNT_ID, repetition.getAccountId())
            .set(REPETITIONS.START_DATE, repetition.getStartDate())
            .set(REPETITIONS.NEXT_DUE_DATE, repetition.getStartDate())
            .set(REPETITIONS.VERSION, 0L)
            .set(REPETITIONS.FREQUENCY_UNIT, repetition.getRepetitionFrequency().getFrequency())
            .set(REPETITIONS.FREQUENCY_VALUE, repetition.getRepetitionFrequency().getValue())
            .set(REPETITIONS.END_TYPE, repetition.getRepetitionEnd().type())
            .set(REPETITIONS.END_DATE, repetition.getRepetitionEnd().endDate())
            .set(REPETITIONS.END_COUNT, repetition.getRepetitionEnd().count())
            .set(REPETITIONS.PAYEE, template.getPayee())
            .set(REPETITIONS.MEMO, template.getMemo())
            .set(REPETITIONS.TYPE, template.getType())
            .set(REPETITIONS.AMOUNT, template.getAmount())
            .set(REPETITIONS.CATEGORY_ID, categoryId(template))
            .returning(REPETITIONS.ID)
            .fetchSingle(REPETITIONS.ID);
    insertTags(id, template, tagIds);
    return id;
  }

  public void update(Repetition stored, Repetition changes, Map<String, Long> tagIds) {
    RecurringTemplate template = changes.getTemplate();
    int updated =
        db.update(REPETITIONS)
            .set(REPETITIONS.START_DATE, changes.getStartDate())
            .set(REPETITIONS.NEXT_DUE_DATE, changes.getStartDate())
            .set(REPETITIONS.FREQUENCY_UNIT, changes.getRepetitionFrequency().getFrequency())
            .set(REPETITIONS.FREQUENCY_VALUE, changes.getRepetitionFrequency().getValue())
            .set(REPETITIONS.END_TYPE, changes.getRepetitionEnd().type())
            .set(REPETITIONS.END_DATE, changes.getRepetitionEnd().endDate())
            .set(REPETITIONS.END_COUNT, changes.getRepetitionEnd().count())
            .set(REPETITIONS.PAYEE, template.getPayee())
            .set(REPETITIONS.MEMO, template.getMemo())
            .set(REPETITIONS.TYPE, template.getType())
            .set(REPETITIONS.AMOUNT, template.getAmount())
            .set(REPETITIONS.CATEGORY_ID, categoryId(template))
            .set(REPETITIONS.VERSION, REPETITIONS.VERSION.plus(1))
            .where(REPETITIONS.ID.eq(stored.getId()))
            .and(REPETITIONS.VERSION.eq(stored.getVersion()))
            .execute();
    requireCurrent(updated, stored);
    db.deleteFrom(REPETITION_TAGS)
        .where(REPETITION_TAGS.REPETITION_ID.eq(stored.getId()))
        .execute();
    insertTags(stored.getId(), template, tagIds);
  }

  public void recordProgress(Repetition repetition, LocalDate last, LocalDate nextDue) {
    int updated =
        db.update(REPETITIONS)
            .set(REPETITIONS.LAST_OCCURRENCE_DATE, last)
            .set(REPETITIONS.NEXT_DUE_DATE, nextDue)
            .set(REPETITIONS.VERSION, REPETITIONS.VERSION.plus(1))
            .where(REPETITIONS.ID.eq(repetition.getId()))
            .and(REPETITIONS.VERSION.eq(repetition.getVersion()))
            .execute();
    requireCurrent(updated, repetition);
    repetition.setLastOccurrenceDate(last);
    repetition.setNextDueDate(nextDue);
    repetition.setVersion(repetition.getVersion() + 1);
  }

  public List<Long> dueIds(Account account, LocalDate today) {
    return db.select(REPETITIONS.ID)
        .from(REPETITIONS)
        .where(REPETITIONS.ACCOUNT_ID.eq(account.getId()))
        .and(REPETITIONS.NEXT_DUE_DATE.le(today))
        .orderBy(REPETITIONS.ID)
        .fetch(REPETITIONS.ID);
  }

  public void delete(Long id) {
    db.deleteFrom(REPETITIONS).where(REPETITIONS.ID.eq(id)).execute();
  }

  private void insertTags(Long id, RecurringTemplate template, Map<String, Long> tagIds) {
    List<RepetitionTagsRecord> links =
        template.getTags().stream()
            .map(Tag::getName)
            .distinct()
            .map(tagIds::get)
            .filter(tagId -> tagId != null)
            .map(tagId -> {
              RepetitionTagsRecord link = db.newRecord(REPETITION_TAGS);
              link.setRepetitionId(id);
              link.setTagId(tagId);
              return link;
            })
            .toList();
    if (!links.isEmpty()) {
      db.batchInsert(links).execute();
    }
  }

  private List<Repetition> fetch(Condition condition) {
    return db.select(
            REPETITIONS.asterisk(),
            CATEGORIES.ID,
            CATEGORIES.NAME,
            CATEGORIES.GROUP_NAME,
            CATEGORIES.KIND,
            CATEGORIES.COLOR,
            CATEGORIES.ICON,
            CATEGORIES.POSITION,
            USERS.TIME_ZONE,
            TAG_NAMES)
        .from(REPETITIONS)
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(REPETITIONS.CATEGORY_ID))
        .join(ACCOUNTS)
        .on(ACCOUNTS.ID.eq(REPETITIONS.ACCOUNT_ID))
        .join(USERS)
        .on(USERS.ID.eq(ACCOUNTS.OWNER_ID))
        .where(condition)
        .orderBy(REPETITIONS.ID)
        .fetch(RepetitionQueries::toRepetition);
  }

  private static void requireCurrent(int updated, Repetition repetition) {
    if (updated == 0) {
      throw new OptimisticLockingFailureException(
          String.format("Repetition %d was changed at the same time!", repetition.getId()));
    }
  }

  private static Long categoryId(RecurringTemplate template) {
    return template.getCategory() == null ? null : template.getCategory().getId();
  }

  private static Repetition toRepetition(Record record) {
    Repetition repetition =
        new Repetition(
            record.get(REPETITIONS.START_DATE),
            RepetitionFrequency.of(
                record.get(REPETITIONS.FREQUENCY_UNIT), record.get(REPETITIONS.FREQUENCY_VALUE)),
            RepetitionEnd.of(
                record.get(REPETITIONS.END_TYPE),
                record.get(REPETITIONS.END_DATE),
                record.get(REPETITIONS.END_COUNT)));
    repetition.setId(record.get(REPETITIONS.ID));
    repetition.setAccountId(record.get(REPETITIONS.ACCOUNT_ID));
    repetition.setLastOccurrenceDate(record.get(REPETITIONS.LAST_OCCURRENCE_DATE));
    repetition.setNextDueDate(record.get(REPETITIONS.NEXT_DUE_DATE));
    repetition.setVersion(record.get(REPETITIONS.VERSION));
    repetition.setTimeZone(record.get(USERS.TIME_ZONE));
    repetition.setTemplate(template(record));
    return repetition;
  }

  private static RecurringTemplate template(Record record) {
    return RecurringTemplate.builder()
        .payee(record.get(REPETITIONS.PAYEE))
        .memo(record.get(REPETITIONS.MEMO))
        .type(record.get(REPETITIONS.TYPE))
        .amount(record.get(REPETITIONS.AMOUNT))
        .category(TransactionQueries.category(record))
        .tags(
            record.get(TAG_NAMES).stream()
                .map(Tag::new)
                .collect(Collectors.toCollection(LinkedHashSet::new)))
        .build();
  }
}
