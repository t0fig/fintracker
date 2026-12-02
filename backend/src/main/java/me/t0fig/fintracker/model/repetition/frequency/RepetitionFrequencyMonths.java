package me.t0fig.fintracker.model.repetition.frequency;

import java.time.LocalDate;

public class RepetitionFrequencyMonths extends RepetitionFrequency {

  public RepetitionFrequencyMonths(int numberOfMonths) {
    super(numberOfMonths, "monthly");
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusMonths((long) getValue() * n);
  }
}
