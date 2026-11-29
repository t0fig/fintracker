package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import me.t0fig.fintracker.model.dto.BankCheckRowDTO;

public record PlannedRow(BankRow row, Status status, Long categoryId) {

  public enum Status {
    NEW,
    DUPLICATE,
    ZERO;

    @JsonValue
    public String wire() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  public BankCheckRowDTO toDTO() {
    return new BankCheckRowDTO(
        row.date(), row.payee(), row.memo(), row.amount(), row.type(), categoryId, status);
  }
}
