package me.t0fig.fintracker.model.repetition_frequency;

import java.time.LocalDate;

public class RepetitionFrequencyYears extends RepetitionFrequency {

  public RepetitionFrequencyYears(int numberOfYears) {
    super(numberOfYears, "yearly");
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusYears((long) getValue() * n);
  }
}
