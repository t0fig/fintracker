package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.time.YearMonth;
import me.t0fig.fintracker.model.dto.MonthTotalDTO;

public record MonthTotal(YearMonth month, BigDecimal income, BigDecimal spending) {

  public MonthTotalDTO toDTO() {
    return new MonthTotalDTO(month.toString(), income, spending);
  }
}
