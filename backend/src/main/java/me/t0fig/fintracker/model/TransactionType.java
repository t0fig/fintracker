package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

public enum TransactionType {
  INCOME,
  EXPENSE;

  @JsonValue
  public String wire() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static TransactionType fromWire(String value) {
    for (TransactionType type : values()) {
      if (type.wire().equals(value)) {
        return type;
      }
    }
    throw new IllegalArgumentException("Invalid type " + value);
  }

  public static TransactionType fromFile(String value) {
    return valueOf(value.strip().toUpperCase(Locale.ROOT));
  }
}
