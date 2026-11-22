package me.t0fig.fintracker.model.repetition_frequency;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
public class RepetitionFrequencyYears extends RepetitionFrequency {

  public RepetitionFrequencyYears(int numberOfYears) {
    super(numberOfYears, "yearly");
  }

  @Override
  public LocalDate getNextDate(LocalDate lastDate) {
    return lastDate.plusYears(super.value);
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusYears((long) super.value * n);
  }
}
