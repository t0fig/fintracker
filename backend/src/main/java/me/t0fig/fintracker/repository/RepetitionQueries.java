package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.REPETITIONS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.CATEGORIES;
import static me.t0fig.fintracker.jooq.Tables.REPETITIONS;
import static me.t0fig.fintracker.jooq.Tables.TRANSACTIONS;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.SelectField;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

@Repository
public class RepetitionQueries {

  private static final List<SelectField<?>> ROW = rowFields();

  private final DSLContext db;
  private final TransactionWriter transactionWriter;

  public RepetitionQueries(DSLContext db, TransactionWriter transactionWriter) {
    this.db = db;
    this.transactionWriter = transactionWriter;
  }

  public List<Repetition> all(Account account) {
    return select(REPETITIONS.ACCOUNT_ID.eq(account.getId()));
  }

  public Optional<Repetition> byId(Long id, Account account) {
    return select(REPETITIONS.ID.eq(id).and(REPETITIONS.ACCOUNT_ID.eq(account.getId()))).stream()
        .findFirst();
  }

  public Optional<Repetition> byId(Long id) {
    return select(REPETITIONS.ID.eq(id)).stream().findFirst();
  }

  public List<Long> allIds() {
    return db.select(REPETITIONS.ID)
        .from(REPETITIONS)
        .orderBy(REPETITIONS.ID)
        .fetch(REPETITIONS.ID);
  }

  public Long insert(Repetition repetition, Map<String, Long> tagIds) {
    Long template = transactionWriter.insert(null, repetition.getTransaction(), tagIds);
    return db.insertInto(REPETITIONS)
        .set(REPETITIONS.ID, REPETITIONS_SEQ.nextval())
        .set(REPETITIONS.ACCOUNT_ID, repetition.getAccountId())
        .set(REPETITIONS.TRANSACTION_ID, template)
        .set(REPETITIONS.START_DATE, repetition.getStartDate())
        .set(REPETITIONS.VERSION, 0L)
        .set(REPETITIONS.FREQUENCY_UNIT, repetition.getRepetitionFrequency().getFrequency())
        .set(REPETITIONS.FREQUENCY_VALUE, repetition.getRepetitionFrequency().getValue())
        .set(REPETITIONS.END_TYPE, repetition.getRepetitionEnd().type())
        .set(REPETITIONS.END_DATE, repetition.getRepetitionEnd().endDate())
        .set(REPETITIONS.END_COUNT, repetition.getRepetitionEnd().count())
        .returning(REPETITIONS.ID)
        .fetchSingle(REPETITIONS.ID);
  }

  public void update(Repetition stored, Repetition changes, Map<String, Long> tagIds) {
    transactionWriter.update(stored.getTransaction().getId(), changes.getTransaction(), tagIds);
    int updated =
        db.update(REPETITIONS)
            .set(REPETITIONS.START_DATE, changes.getStartDate())
            .set(REPETITIONS.FREQUENCY_UNIT, changes.getRepetitionFrequency().getFrequency())
            .set(REPETITIONS.FREQUENCY_VALUE, changes.getRepetitionFrequency().getValue())
            .set(REPETITIONS.END_TYPE, changes.getRepetitionEnd().type())
            .set(REPETITIONS.END_DATE, changes.getRepetitionEnd().endDate())
            .set(REPETITIONS.END_COUNT, changes.getRepetitionEnd().count())
            .set(REPETITIONS.VERSION, REPETITIONS.VERSION.plus(1))
            .where(REPETITIONS.ID.eq(stored.getId()))
            .and(REPETITIONS.VERSION.eq(stored.getVersion()))
            .execute();
    requireCurrent(updated, stored);
  }

  public void recordOccurrence(Repetition repetition, LocalDate last) {
    int updated =
        db.update(REPETITIONS)
            .set(REPETITIONS.LAST_OCCURRENCE_DATE, last)
            .set(REPETITIONS.VERSION, REPETITIONS.VERSION.plus(1))
            .where(REPETITIONS.ID.eq(repetition.getId()))
            .and(REPETITIONS.VERSION.eq(repetition.getVersion()))
            .execute();
    requireCurrent(updated, repetition);
    repetition.setLastOccurrenceDate(last);
    repetition.setVersion(repetition.getVersion() + 1);
  }

  public void delete(Long id) {
    Long template =
        db.deleteFrom(REPETITIONS)
            .where(REPETITIONS.ID.eq(id))
            .returning(REPETITIONS.TRANSACTION_ID)
            .fetchOne(REPETITIONS.TRANSACTION_ID);
    if (template != null) {
      transactionWriter.delete(List.of(template));
    }
  }

  public void deleteAllFor(Long accountId) {
    List<Long> templates =
        db.deleteFrom(REPETITIONS)
            .where(REPETITIONS.ACCOUNT_ID.eq(accountId))
            .returning(REPETITIONS.TRANSACTION_ID)
            .fetch(REPETITIONS.TRANSACTION_ID);
    if (!templates.isEmpty()) {
      transactionWriter.delete(templates);
    }
  }

  private List<Repetition> select(Condition condition) {
    return db.select(ROW)
        .from(REPETITIONS)
        .join(TRANSACTIONS)
        .on(TRANSACTIONS.ID.eq(REPETITIONS.TRANSACTION_ID))
        .leftJoin(CATEGORIES)
        .on(CATEGORIES.ID.eq(TRANSACTIONS.CATEGORY_ID))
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

  private static List<SelectField<?>> rowFields() {
    List<SelectField<?>> fields = new ArrayList<>(TransactionQueries.ROW);
    fields.addAll(
        List.of(
            REPETITIONS.ID,
            REPETITIONS.ACCOUNT_ID,
            REPETITIONS.START_DATE,
            REPETITIONS.LAST_OCCURRENCE_DATE,
            REPETITIONS.VERSION,
            REPETITIONS.FREQUENCY_UNIT,
            REPETITIONS.FREQUENCY_VALUE,
            REPETITIONS.END_TYPE,
            REPETITIONS.END_DATE,
            REPETITIONS.END_COUNT));
    return fields;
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
    repetition.setVersion(record.get(REPETITIONS.VERSION));
    repetition.setTransaction(TransactionQueries.toTransaction(record));
    return repetition;
  }
}
