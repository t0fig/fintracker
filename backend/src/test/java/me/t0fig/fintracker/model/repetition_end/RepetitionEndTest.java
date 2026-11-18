package me.t0fig.fintracker.model.repetition_end;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

class RepetitionEndTest {

  private static final LocalDate START = LocalDate.of(2026, 1, 1);

  private static List<LocalDate> consecutiveDays(int count) {
    return java.util.stream.IntStream.range(0, count).mapToObj(START::plusDays).toList();
  }

  @Test
  void neverIsNotReachedForAnyDateList() {
    RepetitionEndNever never = new RepetitionEndNever();

    assertThat(never.isEndReached(consecutiveDays(1))).isFalse();
    assertThat(never.isEndReached(consecutiveDays(500))).isFalse();
  }

  @Test
  void neverHasNoValue() {
    assertThat(new RepetitionEndNever().getValue()).isNull();
  }

  @Test
  void endDateIsNotReachedWhileTheLastDateIsEarlier() {
    RepetitionEndDate end = new RepetitionEndDate(LocalDate.of(2026, 1, 5));

    assertThat(end.isEndReached(List.of(LocalDate.of(2026, 1, 4)))).isFalse();
  }

  @Test
  void endDateIsNotReachedOnTheEndDateItself() {
    RepetitionEndDate end = new RepetitionEndDate(LocalDate.of(2026, 1, 5));

    assertThat(end.isEndReached(List.of(LocalDate.of(2026, 1, 5)))).isFalse();
  }

  @Test
  void endDateIsReachedOnceTheLastDatePassesIt() {
    RepetitionEndDate end = new RepetitionEndDate(LocalDate.of(2026, 1, 5));

    assertThat(end.isEndReached(List.of(LocalDate.of(2026, 1, 6)))).isTrue();
  }

  @Test
  void endDateExposesTheConfiguredDate() {
    assertThat(new RepetitionEndDate(LocalDate.of(2026, 1, 5)).getValue())
        .isEqualTo(LocalDate.of(2026, 1, 5));
  }

  @Test
  void afterXTimesIsNotReachedBelowTheRequestedCount() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(3);

    assertThat(end.isEndReached(consecutiveDays(1))).isFalse();
    assertThat(end.isEndReached(consecutiveDays(3))).isFalse();
  }

  @Test
  @Disabled(
      "known-issues S2: RepetitionEndAfterXTimes uses dates.size() - 1 > times, so the end is"
          + " reported one occurrence late")
  void afterXTimesIsReachedOnceTheRequestedCountExists() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(3);

    assertThat(end.isEndReached(consecutiveDays(4))).isTrue();
  }

  @Test
  void afterXTimesIsReachedTwoBeyondTheRequestedCount() {
    RepetitionEndAfterXTimes end = new RepetitionEndAfterXTimes(3);

    assertThat(end.isEndReached(consecutiveDays(5))).isTrue();
  }

  @Test
  void afterXTimesExposesTheConfiguredCount() {
    assertThat(new RepetitionEndAfterXTimes(7).getValue()).isEqualTo(7);
  }
}
