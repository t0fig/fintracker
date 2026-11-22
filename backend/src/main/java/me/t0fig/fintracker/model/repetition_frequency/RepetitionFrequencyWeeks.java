package me.t0fig.fintracker.model.repetition_frequency;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
public class RepetitionFrequencyWeeks extends RepetitionFrequency {

  public RepetitionFrequencyWeeks(int numberOfWeeks) {
    super(numberOfWeeks, "weekly");
  }

  @Override
  public LocalDate getNextDate(LocalDate lastDate) {
    return lastDate.plusWeeks(super.value);
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusWeeks((long) super.value * n);
  }
}
