package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Entity
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndDate extends RepetitionEnd {

  private LocalDate endDate;

  public RepetitionEndDate(LocalDate endDate) {
    this.endDate = endDate;
  }

  @Override
  public boolean allows(int index, LocalDate date) {
    return !date.isAfter(endDate);
  }

  @Override
  public boolean hasEndedBefore(LocalDate date, LocalDate start, RepetitionFrequency frequency) {
    return endDate.isBefore(date);
  }
}
