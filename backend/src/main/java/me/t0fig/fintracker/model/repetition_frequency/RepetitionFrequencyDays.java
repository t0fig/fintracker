package me.t0fig.fintracker.model.repetition_frequency;

import java.time.LocalDate;

public class RepetitionFrequencyDays extends RepetitionFrequency {

  public RepetitionFrequencyDays(int numberOfDays) {
    super(numberOfDays, "daily");
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusDays((long) getValue() * n);
  }
}
