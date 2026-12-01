package me.t0fig.fintracker.service;

import java.time.LocalDate;
import java.time.YearMonth;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Dashboard;
import me.t0fig.fintracker.repository.DashboardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class DashboardService {

  static final int RECENT = 5;

  private final DashboardRepository dashboardRepository;

  public DashboardService(DashboardRepository dashboardRepository) {
    this.dashboardRepository = dashboardRepository;
  }

  public Dashboard dashboard(
      Account account,
      LocalDate start,
      LocalDate end,
      LocalDate compareStart,
      LocalDate compareEnd,
      int months) {
    if (start.isAfter(end) || compareStart.isAfter(compareEnd)) {
      throw new InvalidInputException("A period must not end before it starts!");
    }
    if (months < 1 || months > TransactionService.MAX_MONTHS) {
      throw new InvalidInputException(
          String.format("Months must be between 1 and %d!", TransactionService.MAX_MONTHS));
    }
    DashboardRepository.Totals totals =
        dashboardRepository.totals(account, start, end, compareStart, compareEnd);
    return new Dashboard(
        totals.balance(),
        totals.income(),
        totals.spending(),
        totals.compareIncome(),
        totals.compareSpending(),
        totals.uncategorised(),
        dashboardRepository.spendingByCategory(account, start, end),
        dashboardRepository.monthlyTotals(account, YearMonth.from(end), months),
        dashboardRepository.recent(account, RECENT));
  }
}
