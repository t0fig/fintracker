package me.t0fig.fintracker.model;

import me.t0fig.fintracker.model.dto.PayeeDTO;

public record Payee(String name, TransactionType type, Long categoryId) {

  public PayeeDTO toDTO() {
    return new PayeeDTO(name, type, categoryId);
  }
}
