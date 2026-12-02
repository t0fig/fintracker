package me.t0fig.fintracker.model.repetition.frequency;

import java.time.LocalDate;

public class RepetitionFrequencyWeeks extends RepetitionFrequency {

  public RepetitionFrequencyWeeks(int numberOfWeeks) {
    super(numberOfWeeks, "weekly");
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusWeeks((long) getValue() * n);
  }
}
