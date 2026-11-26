package me.t0fig.fintracker.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {

  private TransactionSpecifications() {}

  public static Specification<Transaction> filtered(Account account, TransactionFilter filter) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(cb.equal(root.get("account"), account));
      if (filter.category() != null) {
        predicates.add(cb.equal(root.get("category"), filter.category()));
      }
      if (filter.start() != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("date"), filter.start()));
      }
      if (filter.end() != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("date"), filter.end()));
      }
      if (filter.min() != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), filter.min()));
      }
      if (filter.max() != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("amount"), filter.max()));
      }
      if (filter.tags() != null) {
        for (String tag : filter.tags()) {
          Subquery<Integer> tagged = query.subquery(Integer.class);
          Root<Transaction> correlated = tagged.correlate(root);
          Join<Transaction, Tag> tagJoin = correlated.join("tags");
          tagged.select(cb.literal(1)).where(cb.equal(tagJoin.get("name"), tag));
          predicates.add(cb.exists(tagged));
        }
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }
}
