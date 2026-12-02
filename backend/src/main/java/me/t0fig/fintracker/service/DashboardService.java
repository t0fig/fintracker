package me.t0fig.fintracker.service;

import java.time.LocalDate;
import java.time.YearMonth;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Dashboard;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.repository.TransactionQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class DashboardService {

  static final int RECENT = 5;

  private final TransactionQueries transactionQueries;

  public DashboardService(TransactionQueries transactionQueries) {
    this.transactionQueries = transactionQueries;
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
    TransactionQueries.PeriodTotals totals =
        transactionQueries.periodTotals(account, start, end, compareStart, compareEnd);
    return new Dashboard(
        totals.balance(),
        totals.income(),
        totals.spending(),
        totals.compareIncome(),
        totals.compareSpending(),
        totals.uncategorised(),
        transactionQueries.spendingByCategory(account, TransactionFilter.between(start, end)),
        transactionQueries.monthlyTotals(account, YearMonth.from(end), months),
        transactionQueries.page(account, TransactionFilter.NONE, null, RECENT).transactions());
  }
}
