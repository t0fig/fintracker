package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TransactionFilter(
    LocalDate start,
    LocalDate end,
    TransactionType type,
    List<String> tags,
    BigDecimal min,
    BigDecimal max) {

  public static final TransactionFilter NONE =
      new TransactionFilter(null, null, null, null, null, null);

  public static TransactionFilter of(
      LocalDate start,
      LocalDate end,
      Integer category,
      List<String> tags,
      BigDecimal min,
      BigDecimal max) {
    return new TransactionFilter(
        start,
        end,
        category == null ? null : TransactionType.fromLegacyId(category),
        tags,
        min,
        max);
  }

  public TransactionFilter withType(TransactionType newType) {
    return new TransactionFilter(start, end, newType, tags, min, max);
  }
}
