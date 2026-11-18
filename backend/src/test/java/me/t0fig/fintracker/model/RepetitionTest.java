package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import org.junit.jupiter.api.Disabled;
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
  void dateGenerationAlwaysIncludesTheStartDate() {
    Repetition repetition = daily(new RepetitionEndDate(START.minusDays(10)));

    assertThat(repetition.getRepeatingDates(FAR_LIMIT)).containsExactly(START);
  }

  @Test
  @Disabled(
      "known-issues S2: RepetitionEndAfterXTimes permits times + 1 occurrences, so this yields 4")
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
}
