package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyWeeks;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyYears;
import org.junit.jupiter.api.Test;

class RepetitionTest {

  private static final LocalDate START = LocalDate.of(2026, 1, 1);
  private static final LocalDate FAR_LIMIT = LocalDate.of(2027, 1, 1);

  private static Repetition daily(RepetitionEnd end) {
    return new Repetition(START, new RepetitionFrequencyDays(1), end);
  }

  @Test
  void dateGenerationStopsAtTheEndDate() {
    Repetition repetition = daily(new RepetitionEndDate(LocalDate.of(2026, 1, 5)));

    List<LocalDate> dates = repetition.getRepeatingDates(FAR_LIMIT);

    assertThat(dates)
        .containsExactly(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 1, 2),
            LocalDate.of(2026, 1, 3),
            LocalDate.of(2026, 1, 4),
            LocalDate.of(2026, 1, 5));
  }

  @Test
  void dateGenerationStopsAtTheFetchLimit() {
    Repetition repetition = daily(new RepetitionEndNever());

    List<LocalDate> dates = repetition.getRepeatingDates(LocalDate.of(2026, 1, 3));

    assertThat(dates)
        .containsExactly(
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3));
  }

  @Test
  void anEndBeforeTheStartYieldsNoOccurrence() {
    Repetition repetition = daily(new RepetitionEndDate(START.minusDays(10)));

    assertThat(repetition.getRepeatingDates(FAR_LIMIT)).isEmpty();
  }

  @Test
  void aStartAfterTheLimitYieldsNoOccurrence() {
    Repetition repetition = daily(new RepetitionEndNever());

    assertThat(repetition.getRepeatingDates(START.minusDays(1))).isEmpty();
  }

  @Test
  void aCountOfZeroYieldsNoOccurrence() {
    Repetition repetition = daily(new RepetitionEndAfterXTimes(0));

    assertThat(repetition.getRepeatingDates(FAR_LIMIT)).isEmpty();
  }

  @Test
  void aLargeCountIsAnsweredWithoutGeneratingItsDates() {
    Repetition repetition = daily(new RepetitionEndAfterXTimes(Integer.MAX_VALUE));

    assertTimeoutPreemptively(
        java.time.Duration.ofSeconds(1),
        () -> assertThat(repetition.hasEndedBefore(LocalDate.of(2027, 1, 1))).isFalse());
  }

  @Test
  void dateGenerationYieldsExactlyTheRequestedCount() {
    Repetition repetition = daily(new RepetitionEndAfterXTimes(3));

    assertThat(repetition.getRepeatingDates(FAR_LIMIT)).hasSize(3);
  }

  @Test
  void hasEndedBeforeIsAlwaysFalseForNever() {
    Repetition repetition = daily(new RepetitionEndNever());

    assertThat(repetition.hasEndedBefore(LocalDate.of(3999, 1, 1))).isFalse();
  }

  @Test
  void hasEndedBeforeComparesTheConfiguredEndDate() {
    Repetition repetition = daily(new RepetitionEndDate(LocalDate.of(2026, 1, 5)));

    assertThat(repetition.hasEndedBefore(LocalDate.of(2026, 1, 6))).isTrue();
    assertThat(repetition.hasEndedBefore(LocalDate.of(2026, 1, 5))).isFalse();
    assertThat(repetition.hasEndedBefore(LocalDate.of(2026, 1, 4))).isFalse();
  }

  @Test
  void hasEndedBeforeUsesTheLastGeneratedDateForACount() {
    Repetition repetition = daily(new RepetitionEndAfterXTimes(3));

    assertThat(repetition.hasEndedBefore(LocalDate.of(2026, 1, 10))).isTrue();
    assertThat(repetition.hasEndedBefore(START)).isFalse();
  }

  @Test
  void hasEndedBeforeCountsOccurrencesPastTheYear3000() {
    Repetition repetition =
        new Repetition(
            LocalDate.of(2990, 1, 1),
            new RepetitionFrequencyYears(1),
            new RepetitionEndAfterXTimes(20));

    assertThat(repetition.hasEndedBefore(LocalDate.of(3005, 1, 1))).isFalse();
    assertThat(repetition.hasEndedBefore(LocalDate.of(3010, 1, 1))).isTrue();
  }

  @Test
  void everyCountYieldsExactlyThatManyOccurrences() {
    for (int times = 1; times <= 20; times++) {
      for (RepetitionFrequency frequency :
          List.of(
              new RepetitionFrequencyDays(1),
              new RepetitionFrequencyWeeks(2),
              new RepetitionFrequencyMonths(1),
              new RepetitionFrequencyYears(1))) {
        Repetition repetition =
            new Repetition(START, frequency, new RepetitionEndAfterXTimes(times));

        assertThat(repetition.getRepeatingDates(LocalDate.of(2999, 1, 1)))
            .as("%s, %d times", frequency.getFrequency(), times)
            .hasSize(times);
      }
    }
  }

  @Test
  void theNthMonthlyOccurrenceIsTheStartPlusNMonths() {
    for (LocalDate start = LocalDate.of(2027, 1, 1);
        start.isBefore(LocalDate.of(2029, 1, 1));
        start = start.plusDays(1)) {
      List<LocalDate> dates =
          new Repetition(start, new RepetitionFrequencyMonths(1), new RepetitionEndNever())
              .getRepeatingDates(start.plusMonths(24));

      for (int n = 0; n < dates.size(); n++) {
        assertThat(dates.get(n))
            .as("start %s, occurrence %d", start, n)
            .isEqualTo(start.plusMonths(n));
      }
    }
  }
}
