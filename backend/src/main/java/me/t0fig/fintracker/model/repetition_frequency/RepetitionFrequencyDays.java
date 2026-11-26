package me.t0fig.fintracker.model.repetition_frequency;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
public class RepetitionFrequencyDays extends RepetitionFrequency {

  public RepetitionFrequencyDays(int numberOfDays) {
    super(numberOfDays, "daily");
  }

  @Override
  public LocalDate getNthDate(LocalDate startDate, int n) {
    return startDate.plusDays((long) super.value * n);
  }
}
