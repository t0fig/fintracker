package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import me.t0fig.fintracker.model.dto.CategoryTotalDTO;

public record CategoryTotal(Long categoryId, BigDecimal amount) {

  public CategoryTotalDTO toDTO() {
    return new CategoryTotalDTO(categoryId, amount);
  }
}
