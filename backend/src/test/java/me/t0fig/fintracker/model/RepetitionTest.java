package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.repetition.end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyYears;
import org.junit.jupiter.api.Test;

class RepetitionTest {

  private static final LocalDate START = LocalDate.of(2026, 1, 1);
  private static final LocalDate FAR_LIMIT = LocalDate.of(2027, 1, 1);

  private static Repetition daily(RepetitionEnd end) {
    return new Repetition(START, new RepetitionFrequencyDays(1), end);
  }

  @Test
  void anItemIsDueOnceItsNextDateHasCome() {
    Repetition monthly =
        new Repetition(START, new RepetitionFrequencyMonths(1), new RepetitionEndNever());

    assertThat(monthly.isDueBy(START.minusDays(1))).isFalse();
    assertThat(monthly.isDueBy(START)).isTrue();
    monthly.setLastOccurrenceDate(START);
    assertThat(monthly.isDueBy(LocalDate.of(2026, 1, 31))).isFalse();
    assertThat(monthly.isDueBy(LocalDate.of(2026, 2, 1))).isTrue();
  }

  @Test
  void anItemPastItsEndIsNeverDue() {
    Repetition twice = daily(new RepetitionEndAfterXTimes(2));
    twice.setLastOccurrenceDate(LocalDate.of(2026, 1, 2));

    assertThat(twice.isDueBy(FAR_LIMIT)).isFalse();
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
  void theNextDateIsTheFirstOccurrenceAfterTheGivenDay() {
    Repetition monthly =
        new Repetition(
            LocalDate.of(2026, 1, 31), new RepetitionFrequencyMonths(1), new RepetitionEndNever());

    assertThat(monthly.nextDateAfter(LocalDate.of(2026, 1, 30)))
        .contains(LocalDate.of(2026, 1, 31));
    assertThat(monthly.nextDateAfter(LocalDate.of(2026, 1, 31)))
        .contains(LocalDate.of(2026, 2, 28));
  }

  @Test
  void anEndedRepetitionHasNoNextDate() {
    assertThat(
            daily(new RepetitionEndDate(LocalDate.of(2026, 1, 5)))
                .nextDateAfter(LocalDate.of(2026, 1, 5)))
        .isEmpty();
    assertThat(daily(new RepetitionEndAfterXTimes(3)).nextDateAfter(LocalDate.of(2026, 1, 2)))
        .contains(LocalDate.of(2026, 1, 3));
    assertThat(daily(new RepetitionEndAfterXTimes(3)).nextDateAfter(LocalDate.of(2026, 1, 3)))
        .isEmpty();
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
        Duration.ofSeconds(1),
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
}
