package me.t0fig.fintracker.model.repetition_frequency;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

class RepetitionFrequencyTest {

  @Test
  void daysAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyDays(3).getNextDate(LocalDate.of(2026, 1, 1)))
        .isEqualTo(LocalDate.of(2026, 1, 4));
  }

  @Test
  void weeksAdvanceBySevenDaysPerUnit() {
    assertThat(new RepetitionFrequencyWeeks(2).getNextDate(LocalDate.of(2026, 1, 1)))
        .isEqualTo(LocalDate.of(2026, 1, 15));
  }

  @Test
  void monthsAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyMonths(2).getNextDate(LocalDate.of(2026, 1, 15)))
        .isEqualTo(LocalDate.of(2026, 3, 15));
  }

  @Test
  void yearsAdvanceByTheConfiguredValue() {
    assertThat(new RepetitionFrequencyYears(1).getNextDate(LocalDate.of(2026, 6, 10)))
        .isEqualTo(LocalDate.of(2027, 6, 10));
  }

  @Test
  void daysCrossAYearBoundary() {
    assertThat(new RepetitionFrequencyDays(3).getNextDate(LocalDate.of(2026, 12, 30)))
        .isEqualTo(LocalDate.of(2027, 1, 2));
  }

  @Test
  void monthsClampToTheLastDayOfAShorterMonth() {
    assertThat(new RepetitionFrequencyMonths(1).getNextDate(LocalDate.of(2026, 1, 31)))
        .isEqualTo(LocalDate.of(2026, 2, 28));
  }

  @Test
  @Disabled(
      "known-issues S2: each occurrence is computed from the previous one, so a clamped day"
          + " never recovers. Monthly on the 31st becomes the 28th for good after February")
  void monthsRecoverTheOriginalDayAfterClamping() {
    RepetitionFrequencyMonths monthly = new RepetitionFrequencyMonths(1);
    LocalDate clamped = monthly.getNextDate(LocalDate.of(2026, 1, 31));

    assertThat(monthly.getNextDate(clamped)).isEqualTo(LocalDate.of(2026, 3, 31));
  }

  @Test
  void yearsClampALeapDayToTheTwentyEighth() {
    assertThat(new RepetitionFrequencyYears(1).getNextDate(LocalDate.of(2024, 2, 29)))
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
