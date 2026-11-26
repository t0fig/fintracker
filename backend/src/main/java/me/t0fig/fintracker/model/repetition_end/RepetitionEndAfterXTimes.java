package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.Entity;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Entity
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndAfterXTimes extends RepetitionEnd {

  @Positive(message = "Repetition count must be at least 1!")
  private int times;

  public RepetitionEndAfterXTimes(int times) {
    this.times = times;
  }

  @Override
  public boolean allows(int index, LocalDate date) {
    return index < times;
  }

  @Override
  public boolean hasEndedBefore(LocalDate date, LocalDate start, RepetitionFrequency frequency) {
    return times < 1 || frequency.getNthDate(start, times - 1).isBefore(date);
  }
}
