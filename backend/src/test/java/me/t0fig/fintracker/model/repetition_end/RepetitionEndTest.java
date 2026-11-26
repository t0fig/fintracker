package me.t0fig.fintracker.model.repetition_end;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import org.junit.jupiter.api.Test;

class RepetitionEndTest {

  private static final LocalDate START = LocalDate.of(2026, 1, 1);
  private static final RepetitionFrequency DAILY = new RepetitionFrequencyDays(1);

  @Test
  void neverAllowsEveryOccurrenceAndNeverEnds() {
    RepetitionEndNever never = new RepetitionEndNever();

    assertThat(never.allows(0, START)).isTrue();
    assertThat(never.allows(10_000, START.plusYears(50))).isTrue();
    assertThat(never.hasEndedBefore(LocalDate.of(3999, 1, 1), START, DAILY)).isFalse();
  }

  @Test
  void anEndDateAllowsOccurrencesUpToAndIncludingIt() {
    RepetitionEndDate end = new RepetitionEndDate(LocalDate.of(2026, 1, 5));

    assertThat(end.allows(3, LocalDate.of(2026, 1, 4))).isTrue();
    assertThat(end.allows(4, LocalDate.of(2026, 1, 5))).isTrue();
    assertThat(end.allows(5, LocalDate.of(2026, 1, 6))).isFalse();
  }

  @Test
  void anEndDateHasEndedOnlyAfterItPasses() {
    RepetitionEndDate end = new RepetitionEndDate(LocalDate.of(2026, 1, 5));

    assertThat(end.hasEndedBefore(LocalDate.of(2026, 1, 5), START, DAILY)).isFalse();
    assertThat(end.hasEndedBefore(LocalDate.of(2026, 1, 6), START, DAILY)).isTrue();
  }

  @Test
  void aCountAllowsExactlyThatManyOccurrences() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(3);

    assertThat(end.allows(0, START)).isTrue();
    assertThat(end.allows(2, START)).isTrue();
    assertThat(end.allows(3, START)).isFalse();
  }

  @Test
  void aCountHasEndedAfterItsLastOccurrence() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(3);

    assertThat(end.hasEndedBefore(LocalDate.of(2026, 1, 3), START, DAILY)).isFalse();
    assertThat(end.hasEndedBefore(LocalDate.of(2026, 1, 4), START, DAILY)).isTrue();
  }

  @Test
  void aCountBelowOneAllowsNothingAndHasEnded() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(0);

    assertThat(end.allows(0, START)).isFalse();
    assertThat(end.hasEndedBefore(START, START, DAILY)).isTrue();
  }
}
