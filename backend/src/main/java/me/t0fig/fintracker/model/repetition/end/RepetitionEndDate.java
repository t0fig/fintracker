package me.t0fig.fintracker.model.repetition.end;

import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequency;

@Getter
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndDate extends RepetitionEnd {

  private final LocalDate endDate;

  public RepetitionEndDate(LocalDate endDate) {
    this.endDate = endDate;
  }

  @Override
  public String type() {
    return "date";
  }

  @Override
  public LocalDate endDate() {
    return endDate;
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
