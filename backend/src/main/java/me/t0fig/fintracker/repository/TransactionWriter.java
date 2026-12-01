package me.t0fig.fintracker.repository;

import static me.t0fig.fintracker.jooq.Sequences.TRANSACTIONS_SEQ;
import static me.t0fig.fintracker.jooq.Tables.TAG_TRANSACTION;
import static me.t0fig.fintracker.jooq.Tables.TRANSACTIONS;
import static org.jooq.impl.DSL.generateSeries;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import me.t0fig.fintracker.jooq.tables.records.TagTransactionRecord;
import me.t0fig.fintracker.jooq.tables.records.TransactionsRecord;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class TransactionWriter {

  private final DSLContext db;

  public TransactionWriter(DSLContext db) {
    this.db = db;
  }

  public List<Long> insertAll(
      Long accountId, List<Transaction> transactions, Map<String, Long> tagIds) {
    if (transactions.isEmpty()) {
      return List.of();
    }
    List<Long> ids =
        db.select(TRANSACTIONS_SEQ.nextval())
            .from(generateSeries(1, transactions.size()))
            .fetch(record -> record.value1());
    List<TransactionsRecord> rows = new ArrayList<>();
    List<TagTransactionRecord> links = new ArrayList<>();
    for (int i = 0; i < transactions.size(); i++) {
      Transaction transaction = transactions.get(i);
      Long id = ids.get(i);
      transaction.setId(id);
      rows.add(row(id, accountId, transaction));
      links.addAll(links(id, transaction.getTags(), tagIds));
    }
    db.batchInsert(rows).execute();
    if (!links.isEmpty()) {
      db.batchInsert(links).execute();
    }
    return ids;
  }

  public Long insert(Long accountId, Transaction transaction, Map<String, Long> tagIds) {
    return insertAll(accountId, List.of(transaction), tagIds).getFirst();
  }

  public void update(Long id, Transaction changes, Map<String, Long> tagIds) {
    db.update(TRANSACTIONS)
        .set(TRANSACTIONS.PAYEE, changes.getPayee())
        .set(TRANSACTIONS.MEMO, changes.getMemo())
        .set(TRANSACTIONS.TYPE, changes.getType())
        .set(TRANSACTIONS.AMOUNT, changes.getAmount())
        .set(TRANSACTIONS.DATE, changes.getDate())
        .set(TRANSACTIONS.CATEGORY_ID, categoryId(changes))
        .where(TRANSACTIONS.ID.eq(id))
        .execute();
    db.deleteFrom(TAG_TRANSACTION).where(TAG_TRANSACTION.TRANSACTION_ID.eq(id)).execute();
    List<TagTransactionRecord> links = links(id, changes.getTags(), tagIds);
    if (!links.isEmpty()) {
      db.batchInsert(links).execute();
    }
  }

  public void categorise(Collection<Long> ids, Long categoryId) {
    db.update(TRANSACTIONS)
        .set(TRANSACTIONS.CATEGORY_ID, categoryId)
        .where(TRANSACTIONS.ID.in(ids))
        .execute();
  }

  public void delete(Collection<Long> ids) {
    db.deleteFrom(TAG_TRANSACTION).where(TAG_TRANSACTION.TRANSACTION_ID.in(ids)).execute();
    db.deleteFrom(TRANSACTIONS).where(TRANSACTIONS.ID.in(ids)).execute();
  }

  private TransactionsRecord row(Long id, Long accountId, Transaction transaction) {
    TransactionsRecord row = db.newRecord(TRANSACTIONS);
    row.setId(id);
    row.setAccountId(accountId);
    row.setPayee(transaction.getPayee());
    row.setMemo(transaction.getMemo());
    row.setType(transaction.getType());
    row.setAmount(transaction.getAmount());
    row.setDate(transaction.getDate());
    row.setCategoryId(categoryId(transaction));
    return row;
  }

  private List<TagTransactionRecord> links(
      Long id, Collection<Tag> tags, Map<String, Long> tagIds) {
    return tags.stream()
        .map(Tag::getName)
        .distinct()
        .map(tagIds::get)
        .filter(tagId -> tagId != null)
        .map(tagId -> {
          TagTransactionRecord link = db.newRecord(TAG_TRANSACTION);
          link.setTransactionId(id);
          link.setTagId(tagId);
          return link;
        })
        .toList();
  }

  private static Long categoryId(Transaction transaction) {
    return transaction.getCategory() == null ? null : transaction.getCategory().getId();
  }
}
