package me.t0fig.fintracker.model.repetition.frequency;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RepetitionFrequencyTest {

  @Test
  void daysAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyDays(3).getNthDate(LocalDate.of(2026, 1, 1), 1))
        .isEqualTo(LocalDate.of(2026, 1, 4));
  }

  @Test
  void weeksAdvanceBySevenDaysPerUnit() {
    assertThat(new RepetitionFrequencyWeeks(2).getNthDate(LocalDate.of(2026, 1, 1), 1))
        .isEqualTo(LocalDate.of(2026, 1, 15));
  }

  @Test
  void monthsAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyMonths(2).getNthDate(LocalDate.of(2026, 1, 15), 1))
        .isEqualTo(LocalDate.of(2026, 3, 15));
  }

  @Test
  void yearsAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyYears(1).getNthDate(LocalDate.of(2026, 6, 10), 1))
        .isEqualTo(LocalDate.of(2027, 6, 10));
  }

  @Test
  void daysCrossAYearBoundary() {
    assertThat(new RepetitionFrequencyDays(3).getNthDate(LocalDate.of(2026, 12, 30), 1))
        .isEqualTo(LocalDate.of(2027, 1, 2));
  }

  @Test
  void monthsClampToTheLastDayOfAShorterMonth() {
    assertThat(new RepetitionFrequencyMonths(1).getNthDate(LocalDate.of(2026, 1, 31), 1))
        .isEqualTo(LocalDate.of(2026, 2, 28));
  }

  @Test
  void theNthMonthIsCountedFromTheStartSoClampingNeverCompounds() {
    RepetitionFrequencyMonths monthly = new RepetitionFrequencyMonths(1);
    LocalDate start = LocalDate.of(2026, 1, 31);

    assertThat(monthly.getNthDate(start, 1)).isEqualTo(LocalDate.of(2026, 2, 28));
    assertThat(monthly.getNthDate(start, 2)).isEqualTo(LocalDate.of(2026, 3, 31));
  }

  @Test
  void theNthDateScalesByTheConfiguredValue() {
    LocalDate start = LocalDate.of(2026, 1, 1);

    assertThat(new RepetitionFrequencyDays(3).getNthDate(start, 2))
        .isEqualTo(LocalDate.of(2026, 1, 7));
    assertThat(new RepetitionFrequencyWeeks(2).getNthDate(start, 2))
        .isEqualTo(LocalDate.of(2026, 1, 29));
    assertThat(new RepetitionFrequencyYears(2).getNthDate(start, 2))
        .isEqualTo(LocalDate.of(2030, 1, 1));
    assertThat(new RepetitionFrequencyMonths(1).getNthDate(start, 0)).isEqualTo(start);
  }

  @Test
  void yearsClampALeapDayToTheTwentyEighth() {
    assertThat(new RepetitionFrequencyYears(1).getNthDate(LocalDate.of(2024, 2, 29), 1))
        .isEqualTo(LocalDate.of(2025, 2, 28));
  }

  @Test
  void fromModifierTypeBuildsTheMatchingSubclass() {
    assertThat(RepetitionFrequency.fromModifierType(RepetitionFrequencyType.DAYS, 1))
        .isInstanceOf(RepetitionFrequencyDays.class)
        .extracting(RepetitionFrequency::getFrequency)
        .isEqualTo("daily");
    assertThat(RepetitionFrequency.fromModifierType(RepetitionFrequencyType.WEEKS, 1))
        .isInstanceOf(RepetitionFrequencyWeeks.class);
    assertThat(RepetitionFrequency.fromModifierType(RepetitionFrequencyType.MONTHS, 1))
        .isInstanceOf(RepetitionFrequencyMonths.class);
    assertThat(RepetitionFrequency.fromModifierType(RepetitionFrequencyType.YEARS, 1))
        .isInstanceOf(RepetitionFrequencyYears.class);
  }

  @Test
  void fromModifierTypeCarriesTheQuantity() {
    assertThat(RepetitionFrequency.fromModifierType(RepetitionFrequencyType.WEEKS, 4).getValue())
        .isEqualTo(4);
  }
}
