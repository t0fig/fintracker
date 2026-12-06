package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Transaction;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DemoSeederTest {

  private final DemoSeeder seeder = new DemoSeeder(null, null, null, Clock.systemUTC());

  private List<Transaction> seed(LocalDate today) {
    return seeder.everyday(today, YearMonth.from(today).minusMonths(DemoSeeder.MONTHS - 1));
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-12-01", "2026-12-15", "2026-12-31", "2027-02-28", "2028-02-29"})
  void noRowIsDatedAfterTodayAndEveryOneOfTheTwelveMonthsHasRows(String day) {
    LocalDate today = LocalDate.parse(day);
    YearMonth first = YearMonth.from(today).minusMonths(DemoSeeder.MONTHS - 1);

    List<Transaction> rows = seed(today);

    assertThat(rows).allSatisfy(row -> assertThat(row.getDate()).isBetween(first.atDay(1), today));
    assertThat(rows.stream().map(row -> YearMonth.from(row.getDate())).distinct())
        .hasSize(DemoSeeder.MONTHS);
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-12-01", "2026-12-15", "2026-12-31"})
  void theCurrentMonthPutsABudgetInEachState(String day) {
    LocalDate today = LocalDate.parse(day);

    Map<String, BigDecimal> spent =
        seed(today).stream()
            .filter(row -> YearMonth.from(row.getDate()).equals(YearMonth.from(today)))
            .filter(row -> row.getCategory() != null)
            .collect(
                Collectors.groupingBy(
                    row -> row.getCategory().getName(),
                    Collectors.reducing(BigDecimal.ZERO, Transaction::getAmount, BigDecimal::add)));

    assertThat(spent.get("Shopping")).isGreaterThan(new BigDecimal("120"));
    assertThat(spent.get("Eating out")).isBetween(new BigDecimal("120"), new BigDecimal("150"));
    assertThat(spent.get("Groceries")).isLessThan(new BigDecimal("320"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"2026-12-15"})
  void theSameDayAlwaysGivesTheSameRows(String day) {
    LocalDate today = LocalDate.parse(day);

    assertThat(seed(today).stream().map(Transaction::matchKey).toList())
        .isEqualTo(seed(today).stream().map(Transaction::matchKey).toList());
  }
}
