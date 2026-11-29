package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import me.t0fig.fintracker.exception.InvalidInputException;

public record TransactionFilter(
    LocalDate start,
    LocalDate end,
    TransactionType type,
    List<Long> categoryIds,
    boolean uncategorised,
    List<String> tags,
    BigDecimal min,
    BigDecimal max,
    String query,
    String payee) {

  public static final String UNCATEGORISED = "none";
  public static final int MAX_QUERY_LENGTH = 255;

  public static final TransactionFilter NONE = between(null, null);

  public static TransactionFilter between(LocalDate start, LocalDate end) {
    return new TransactionFilter(start, end, null, List.of(), false, null, null, null, null, null);
  }

  public static TransactionFilter of(
      LocalDate start,
      LocalDate end,
      TransactionType type,
      List<String> categoryIds,
      List<String> tags,
      BigDecimal min,
      BigDecimal max,
      String query) {
    List<Long> ids = new ArrayList<>();
    boolean uncategorised = false;
    for (String value : categoryIds == null ? List.<String>of() : categoryIds) {
      if (UNCATEGORISED.equals(value)) {
        uncategorised = true;
      } else {
        ids.add(categoryId(value));
      }
    }
    String text = query == null || query.isBlank() ? null : query.strip();
    if (text != null && text.length() > MAX_QUERY_LENGTH) {
      throw new InvalidInputException(
          String.format("Search text must be at most %d characters!", MAX_QUERY_LENGTH));
    }
    return new TransactionFilter(
        start, end, type, List.copyOf(ids), uncategorised, tags, min, max, text, null);
  }

  private static Long categoryId(String value) {
    try {
      return Long.valueOf(value);
    } catch (NumberFormatException e) {
      throw new InvalidInputException(String.format("Invalid category id %s!", value));
    }
  }

  public boolean filtersCategories() {
    return uncategorised || !categoryIds.isEmpty();
  }

  public TransactionFilter withType(TransactionType newType) {
    return new TransactionFilter(
        start, end, newType, categoryIds, uncategorised, tags, min, max, query, payee);
  }

  public TransactionFilter withPayee(String newPayee) {
    String exact = newPayee == null || newPayee.isBlank() ? null : newPayee.strip();
    if (exact != null && exact.length() > MAX_QUERY_LENGTH) {
      throw new InvalidInputException(
          String.format("Payee must be at most %d characters!", MAX_QUERY_LENGTH));
    }
    return new TransactionFilter(
        start, end, type, categoryIds, uncategorised, tags, min, max, query, exact);
  }
}
