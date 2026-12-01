package me.t0fig.fintracker.model.repetition_end;

import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@EqualsAndHashCode(callSuper = false)
public class RepetitionEndNever extends RepetitionEnd {

  @Override
  public String type() {
    return "never";
  }

  @Override
  public boolean allows(int index, LocalDate date) {
    return true;
  }

  @Override
  public boolean hasEndedBefore(LocalDate date, LocalDate start, RepetitionFrequency frequency) {
    return false;
  }
}
