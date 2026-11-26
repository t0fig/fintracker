package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyDays;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyWeeks;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyYears;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

class RepetitionDatesPropertyTest {

  private static final LocalDate EPOCH = LocalDate.of(2020, 1, 1);

  @Provide
  Arbitrary<RepetitionFrequency> frequencies() {
    Arbitrary<Integer> values = Arbitraries.integers().between(1, 6);
    return Arbitraries.<RepetitionFrequency>oneOf(
        values.map(RepetitionFrequencyDays::new),
        values.map(RepetitionFrequencyWeeks::new),
        values.map(RepetitionFrequencyMonths::new),
        values.map(RepetitionFrequencyYears::new));
  }

  @Provide
  Arbitrary<LocalDate> dates() {
    return Arbitraries.integers().between(0, 365 * 20).map(EPOCH::plusDays);
  }

  @Provide
  Arbitrary<Repetition> repetitions() {
    return Combinators.combine(
            frequencies(),
            dates(),
            Arbitraries.integers().between(0, 2),
            Arbitraries.integers().between(1, 20))
        .as(
            (frequency, start, kind, n) ->
                new Repetition(
                    start,
                    frequency,
                    switch (kind) {
                      case 0 -> new RepetitionEndNever();
                      case 1 -> new RepetitionEndDate(start.plusDays(n * 10L));
                      default -> new RepetitionEndAfterXTimes(n);
                    }));
  }

  @Property
  void withoutAnEndDatesIncreaseAndStopOnlyAtTheLimit(
      @ForAll("frequencies") RepetitionFrequency frequency,
      @ForAll("dates") LocalDate start,
      @ForAll @IntRange(min = 0, max = 400) int horizonDays) {
    LocalDate limit = start.plusDays(horizonDays);

    List<LocalDate> dates =
        new Repetition(start, frequency, new RepetitionEndNever()).getRepeatingDates(limit);

    assertThat(dates.getFirst()).isEqualTo(start);
    assertStrictlyIncreasing(dates);
    assertThat(dates).allSatisfy(date -> assertThat(date).isBetween(start, limit));
    assertThat(frequency.getNthDate(start, dates.size())).isAfter(limit);
  }

  @Property
  void anEndDateIsReachedButNeverPassed(
      @ForAll("frequencies") RepetitionFrequency frequency,
      @ForAll("dates") LocalDate start,
      @ForAll @IntRange(min = 0, max = 400) int endOffsetDays) {
    LocalDate end = start.plusDays(endOffsetDays);

    List<LocalDate> dates =
        new Repetition(start, frequency, new RepetitionEndDate(end))
            .getRepeatingDates(start.plusYears(5));

    assertStrictlyIncreasing(dates);
    assertThat(dates).allSatisfy(date -> assertThat(date).isBeforeOrEqualTo(end));
    assertThat(frequency.getNthDate(start, dates.size())).isAfter(end);
  }

  @Property
  void onceEndedARepetitionStaysEnded(
      @ForAll("repetitions") Repetition repetition,
      @ForAll @IntRange(min = 0, max = 3000) int a,
      @ForAll @IntRange(min = 0, max = 3000) int b) {
    LocalDate earlier = repetition.getStartDate().plusDays(Math.min(a, b));
    LocalDate later = repetition.getStartDate().plusDays(Math.max(a, b));

    if (repetition.hasEndedBefore(earlier)) {
      assertThat(repetition.hasEndedBefore(later)).isTrue();
    }
  }

  @Property
  void aCountYieldsExactlyThatManyOccurrences(
      @ForAll("frequencies") RepetitionFrequency frequency,
      @ForAll("dates") LocalDate start,
      @ForAll @IntRange(min = 1, max = 50) int times) {
    Repetition repetition = new Repetition(start, frequency, new RepetitionEndAfterXTimes(times));

    assertThat(repetition.getRepeatingDates(LocalDate.of(2999, 1, 1))).hasSize(times);
  }

  @Property
  void theNthMonthlyOccurrenceIsTheStartPlusNMonths(
      @ForAll("dates") LocalDate start, @ForAll @IntRange(min = 0, max = 30) int n) {
    List<LocalDate> dates =
        new Repetition(start, new RepetitionFrequencyMonths(1), new RepetitionEndNever())
            .getRepeatingDates(start.plusMonths(n));

    assertThat(dates.get(n)).isEqualTo(start.plusMonths(n));
  }

  private static void assertStrictlyIncreasing(List<LocalDate> dates) {
    for (int i = 1; i < dates.size(); i++) {
      assertThat(dates.get(i)).isAfter(dates.get(i - 1));
    }
  }
}
