package me.t0fig.fintracker.model.dto;

import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.DAYS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.MONTHS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.WEEKS;
import static me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyType.YEARS;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

public record RepetitionDTO(
    Long id,
    @JsonProperty("start_date") @NotNull(message = "Repetition start date is not provided!")
        LocalDate startDate,
    @NotNull(message = "Repetition frequency is not provided!") @Valid
        RepetitionFrequencyDTO frequency,
    @JsonProperty("ending_condition") @NotNull(message = "Repetition end is not provided!") @Valid
        RepetitionEndDTO endingCondition,
    @JsonProperty("transaction")
        @NotNull(message = "Repetition transaction is not provided!")
        @Valid
        RecurringTransactionDTO transactionDTO,
    Boolean ended,
    @JsonProperty("next_date")
        @Schema(
            types = {"string", "null"},
            format = "date")
        LocalDate nextDate) {

  private static final int MAX_YEARS_BACK = 10;

  public Repetition toRepetition(LocalDate today) {
    if (startDate.isBefore(today.minusYears(MAX_YEARS_BACK))) {
      throw new InvalidInputException(
          String.format(
              "Repetition start date must be at most %d years in the past!", MAX_YEARS_BACK));
    }
    Repetition repetition = new Repetition();
    repetition.setStartDate(startDate);
    repetition.setRepetitionFrequency(toFrequency(frequency));
    repetition.setRepetitionEnd(toEnd(endingCondition));
    repetition.setTransaction(transactionDTO.toTransaction(startDate));
    return repetition;
  }

  private RepetitionEnd toEnd(RepetitionEndDTO end) {
    String type = end.type();
    if (type == null) {
      throw new InvalidInputException("Repetition end type is not provided!");
    }
    return switch (type) {
      case "never" -> new RepetitionEndNever();
      case "date" -> {
        LocalDate date = end.date();
        if (date == null) {
          throw new InvalidInputException("Repetition end date is not provided!");
        }
        if (date.isBefore(startDate)) {
          throw new InvalidInputException("Repetition end date must not be before its start date!");
        }
        yield new RepetitionEndDate(date);
      }
      case "count" -> {
        Integer count = end.count();
        if (count == null || count < 1) {
          throw new InvalidInputException(
              "Repetition count is not provided or is invalid (it should be at least 1)!");
        }
        yield new RepetitionEndAfterXTimes(count);
      }
      default ->
          throw new InvalidInputException(
              String.format("Invalid repetition end type with value %s is provided!", type));
    };
  }

  private RepetitionFrequency toFrequency(RepetitionFrequencyDTO frequencyDTO) {
    String type = frequencyDTO.type();
    if (type == null || type.isBlank()) {
      throw new InvalidInputException("Repetition frequency type is not provided!");
    }
    Integer value = frequencyDTO.value();
    if (value == null || value < 1) {
      throw new InvalidInputException("Repetition frequency value is not provided or is invalid!");
    }
    return switch (type) {
      case "daily" -> RepetitionFrequency.fromModifierType(DAYS, value);
      case "weekly" -> RepetitionFrequency.fromModifierType(WEEKS, value);
      case "monthly" -> RepetitionFrequency.fromModifierType(MONTHS, value);
      case "yearly" -> RepetitionFrequency.fromModifierType(YEARS, value);
      default ->
          throw new InvalidInputException(
              String.format("Invalid repetition frequency type with value %s is provided!", type));
    };
  }
}
