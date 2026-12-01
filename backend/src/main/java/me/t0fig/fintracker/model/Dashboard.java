package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.util.List;
import me.t0fig.fintracker.model.dto.DashboardDTO;

public record Dashboard(
    BigDecimal balance,
    BigDecimal income,
    BigDecimal spending,
    BigDecimal compareIncome,
    BigDecimal compareSpending,
    int uncategorised,
    List<CategoryTotal> spendingByCategory,
    List<MonthTotal> monthlyTotals,
    List<Transaction> recent) {

  public DashboardDTO toDTO() {
    return new DashboardDTO(
        balance,
        income,
        spending,
        compareIncome,
        compareSpending,
        uncategorised,
        spendingByCategory.stream().map(CategoryTotal::toDTO).toList(),
        monthlyTotals.stream().map(MonthTotal::toDTO).toList(),
        recent.stream().map(Transaction::toDTO).toList());
  }
}
