package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum CategoryKind {
  INCOME,
  EXPENSE,
  TRANSFER;

  public static CategoryKind of(TransactionType type) {
    return type == TransactionType.INCOME ? INCOME : EXPENSE;
  }

  public boolean accepts(TransactionType type) {
    return this == TRANSFER || this == of(type);
  }

  @JsonValue
  public String wire() {
    return name().toLowerCase(Locale.ROOT);
  }
}
