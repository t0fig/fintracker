package me.t0fig.fintracker.repository;

import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Repository
public class AccountLocks {

  private final DSLContext db;

  public AccountLocks(DSLContext db) {
    this.db = db;
  }

  public void lockUntilCommit(Long accountId) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalStateException("An account lock needs a transaction to hold it!");
    }
    db.fetch("select pg_advisory_xact_lock({0})", DSL.val(accountId));
  }
}
