package me.t0fig.fintracker.model.repetition_frequency;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
public class RepetitionFrequencyMonths extends RepetitionFrequency {

  public RepetitionFrequencyMonths(int numberOfMonths) {
    super(numberOfMonths, "monthly");
  }

  @Override
  public LocalDate getNextDate(LocalDate lastDate) {
    return lastDate.plusMonths(super.value);
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusMonths((long) super.value * n);
  }
}
