package me.t0fig.fintracker.model;

import me.t0fig.fintracker.model.dto.BankSkippedRowDTO;

public record SkippedRow(int line, String reason) {

  public BankSkippedRowDTO toDTO() {
    return new BankSkippedRowDTO(line, reason);
  }
}
