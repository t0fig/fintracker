package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import me.t0fig.fintracker.exception.InvalidInputException;

public enum TransactionType {
  INCOME,
  EXPENSE;

  @JsonValue
  public String wire() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static TransactionType fromLegacyId(int id) {
    return switch (id) {
      case 0 -> INCOME;
      case 1 -> EXPENSE;
      default -> throw new InvalidInputException(String.format("Invalid category %d!", id));
    };
  }
}
