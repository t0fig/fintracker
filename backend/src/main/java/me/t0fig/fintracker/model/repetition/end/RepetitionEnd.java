package me.t0fig.fintracker.model.repetition.end;

import java.time.LocalDate;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequency;

public abstract class RepetitionEnd {

  public static RepetitionEnd of(String type, LocalDate date, Integer count) {
    return switch (type) {
      case "never" -> new RepetitionEndNever();
      case "date" -> new RepetitionEndDate(date);
      case "count" -> new RepetitionEndAfterXTimes(count);
      default ->
          throw new InvalidInputException(
              String.format("Invalid repetition end type with value %s is provided!", type));
    };
  }

  public abstract String type();

  public LocalDate endDate() {
    return null;
  }

  public Integer count() {
    return null;
  }

  public abstract boolean allows(int index, LocalDate date);

  public abstract boolean hasEndedBefore(
      LocalDate date, LocalDate start, RepetitionFrequency frequency);
}
