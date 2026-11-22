package me.t0fig.fintracker.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {

  private TransactionSpecifications() {}

  public static Specification<Transaction> filtered(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Category category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(cb.equal(root.get("account"), account));
      if (category != null) {
        predicates.add(cb.equal(root.get("category"), category));
      }
      if (startDate != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("date"), startDate));
      }
      if (endDate != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("date"), endDate));
      }
      if (minAmount != null) {
        predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
      }
      if (maxAmount != null) {
        predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
      }
      if (tags != null) {
        for (String tag : tags) {
          Subquery<Long> tagged = query.subquery(Long.class);
          Root<Transaction> candidate = tagged.from(Transaction.class);
          Join<Transaction, Tag> tagJoin = candidate.join("tags");
          tagged
              .select(candidate.get("id"))
              .where(cb.equal(candidate, root), cb.equal(tagJoin.get("name"), tag));
          predicates.add(cb.exists(tagged));
        }
      }
      return cb.and(predicates.toArray(Predicate[]::new));
    };
  }
}
