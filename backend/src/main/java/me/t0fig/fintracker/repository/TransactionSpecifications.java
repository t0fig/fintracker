package me.t0fig.fintracker.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import org.springframework.data.jpa.domain.Specification;

public final class TransactionSpecifications {

  private static final char LIKE_ESCAPE = '\\';

  private TransactionSpecifications() {}

  static String escapeLike(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  public static Specification<Transaction> categorisedPayees(
      Account account, Collection<String> lowerCasePayees) {
    return (root, query, cb) ->
        cb.and(
            cb.equal(root.get("account"), account),
            cb.isNotNull(root.get("category")),
            cb.lower(root.get("payee")).in(lowerCasePayees));
  }

  public static Specification<Transaction> countedInTotals() {
    return (root, query, cb) -> {
      Join<Transaction, Category> category = root.join("category", JoinType.LEFT);
      return cb.or(
          cb.isNull(category.get("id")), cb.notEqual(category.get("kind"), CategoryKind.TRANSFER));
    };
  }

  public static Specification<Transaction> filtered(Account account, TransactionFilter filter) {
    return (root, query, cb) -> {
      List<Predicate> predicates = new ArrayList<>();
      predicates.add(cb.equal(root.get("account"), account));
      if (filter.type() != null) {
        predicates.add(cb.equal(root.get("type"), filter.type()));
      }
      if (filter.filtersCategories()) {
        List<Predicate> anyOf = new ArrayList<>();
        if (!filter.categoryIds().isEmpty()) {
          anyOf.add(root.get("category").get("id").in(filter.categoryIds()));
        }
        if (filter.uncategorised()) {
          anyOf.add(cb.isNull(root.get("category")));
        }
        predicates.add(cb.or(anyOf.toArray(Predicate[]::new)));
      }
      if (filter.query() != null) {
        String pattern = "%" + escapeLike(filter.query().toLowerCase(Locale.ROOT)) + "%";
        predicates.add(
            cb.or(
                cb.like(cb.lower(root.get("payee")), pattern, LIKE_ESCAPE),
                cb.like(cb.lower(root.get("memo")), pattern, LIKE_ESCAPE)));
      }
      if (filter.payee() != null) {
        predicates.add(
            cb.equal(cb.lower(root.get("payee")), filter.payee().toLowerCase(Locale.ROOT)));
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
