package me.t0fig.fintracker.model.dto;

import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.DAYS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.MONTHS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.WEEKS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.YEARS;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

public record RepetitionDTO(Long id,
                            @JsonProperty("start_date") @JsonFormat(pattern = "dd.MM.yyyy") LocalDate startDate,
                            RepeatingModifierDTO frequency,
                            @JsonProperty("ending_condition") RepeatingEndDTO endingCondition,
                            @JsonProperty("transaction") TransactionDTO transactionDTO,
                            Boolean ended) {

  public Repetition toRepetition() {
    Repetition repetition = new Repetition();
    repetition.setStartDate(startDate);
    repetition.setRepetitionFrequency(repeatingModifierFromDTO(frequency));
    repetition.setRepetitionEnd(repeatingEndFromDTO(endingCondition));
    repetition.setTransaction(transactionDTO.toTransaction());
    return repetition;
  }

  private RepetitionEnd repeatingEndFromDTO(RepeatingEndDTO repeatingEndDTO) {
    String type = repeatingEndDTO.type();
    if (type == null) {
      throw new IllegalArgumentException("Repeating end type is not provided!");
    }
    return switch (type) {
      case "never" -> new RepetitionEndNever();
      case "date" -> {
        LocalDate date = repeatingEndDTO.date();
        if (date == null) {
          throw new IllegalArgumentException("Repeating end date is not provided!");
        }
        yield new RepetitionEndDate(date);
      }
      case "count" -> {
        Integer count = repeatingEndDTO.count();
        if (count == null) {
          throw new IllegalArgumentException("Repetition count is not provided!");
        }
        yield new RepetitionEndAfterXTimes(count);
      }
      default -> throw new IllegalArgumentException(String.format("Invalid repetition end type with value %s is provided!", type));
    };
  }

  private RepetitionFrequency repeatingModifierFromDTO(RepeatingModifierDTO modifier) {
    String type = modifier.type();
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("Repetition frequency type is not provided!");
    }
    Integer value = modifier.value();
    if (value == null || value < 1) {
      throw new IllegalArgumentException("Repetition frequency value is not provided or is invalid!");
    }
    return switch (type) {
      case "daily" -> RepetitionFrequency.fromModifierType(DAYS, value);
      case "weekly" -> RepetitionFrequency.fromModifierType(WEEKS, value);
      case "monthly" -> RepetitionFrequency.fromModifierType(MONTHS, value);
      case "yearly" -> RepetitionFrequency.fromModifierType(YEARS, value);
      default -> throw new IllegalArgumentException(String.format("Invalid repetition frequency type with value %s is provided!", type));
    };
  }
}
