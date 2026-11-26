package me.t0fig.fintracker.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.domain.Specification;

class TransactionTotalsImpl implements TransactionTotals {

  private final EntityManager entityManager;

  TransactionTotalsImpl(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public BigDecimal sumAmount(Specification<Transaction> specification) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<BigDecimal> query = cb.createQuery(BigDecimal.class);
    Root<Transaction> root = query.from(Transaction.class);
    query.select(cb.coalesce(cb.sum(root.get("amount")), BigDecimal.ZERO));
    query.where(specification.toPredicate(root, query, cb));
    return entityManager.createQuery(query).getSingleResult();
  }
}
