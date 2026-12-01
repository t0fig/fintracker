package me.t0fig.fintracker.model.repetition_end;

import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Getter
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndAfterXTimes extends RepetitionEnd {

  private final int times;

  public RepetitionEndAfterXTimes(int times) {
    this.times = times;
  }

  @Override
  public String type() {
    return "count";
  }

  @Override
  public Integer count() {
    return times;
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
