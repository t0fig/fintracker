package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BankRow(
    LocalDate date, String payee, String memo, BigDecimal amount, TransactionType type) {

  public boolean isZero() {
    return amount.signum() == 0;
  }
}
