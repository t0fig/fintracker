package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public record DashboardDTO(
    BigDecimal balance,
    BigDecimal income,
    BigDecimal spending,
    @JsonProperty("compare_income") BigDecimal compareIncome,
    @JsonProperty("compare_spending") BigDecimal compareSpending,
    @JsonProperty("uncategorised_count") int uncategorisedCount,
    @JsonProperty("spending_by_category") List<CategoryTotalDTO> spendingByCategory,
    @JsonProperty("monthly_totals") List<MonthTotalDTO> monthlyTotals,
    List<TransactionDTO> recent) {}
