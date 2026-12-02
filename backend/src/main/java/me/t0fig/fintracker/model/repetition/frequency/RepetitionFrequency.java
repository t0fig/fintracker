package me.t0fig.fintracker.model.repetition.frequency;

import java.time.LocalDate;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import me.t0fig.fintracker.exception.InvalidInputException;

@Getter
@EqualsAndHashCode
@ToString
public abstract class RepetitionFrequency {

  private final int value;
  private final String frequency;

  protected RepetitionFrequency(int value, String frequency) {
    this.value = value;
    this.frequency = frequency;
  }

  public static RepetitionFrequency fromModifierType(RepetitionFrequencyType type, int quantity) {
    return switch (type) {
      case DAYS -> new RepetitionFrequencyDays(quantity);
      case WEEKS -> new RepetitionFrequencyWeeks(quantity);
      case MONTHS -> new RepetitionFrequencyMonths(quantity);
      case YEARS -> new RepetitionFrequencyYears(quantity);
    };
  }

  public static RepetitionFrequency of(String unit, int value) {
    return switch (unit) {
      case "daily" -> new RepetitionFrequencyDays(value);
      case "weekly" -> new RepetitionFrequencyWeeks(value);
      case "monthly" -> new RepetitionFrequencyMonths(value);
      case "yearly" -> new RepetitionFrequencyYears(value);
      default ->
          throw new InvalidInputException(
              String.format("Invalid repetition frequency type with value %s is provided!", unit));
    };
  }

  public abstract LocalDate getNthDate(LocalDate startDate, int n);
}
