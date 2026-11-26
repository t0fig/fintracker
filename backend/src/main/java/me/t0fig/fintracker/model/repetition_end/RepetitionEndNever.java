package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.Entity;
import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Entity
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndNever extends RepetitionEnd {

  @Override
  public boolean allows(int index, LocalDate date) {
    return true;
  }

  @Override
  public boolean hasEndedBefore(LocalDate date, LocalDate start, RepetitionFrequency frequency) {
    return false;
  }
}
