package me.t0fig.fintracker.model;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.Data;
import lombok.NoArgsConstructor;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.model.dto.RepetitionEndDTO;
import me.t0fig.fintracker.model.dto.RepetitionFrequencyDTO;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Data
@NoArgsConstructor
public class Repetition {

  private Long id;

  private Long accountId;

  private LocalDate startDate;

  private LocalDate lastOccurrenceDate;

  private long version;

  private RepetitionFrequency repetitionFrequency;

  private RepetitionEnd repetitionEnd;

  private Transaction transaction;

  private String timeZone = User.DEFAULT_TIME_ZONE;

  public Repetition(
      LocalDate startDate, RepetitionFrequency repetitionFrequency, RepetitionEnd repetitionEnd) {
    this.startDate = startDate;
    this.repetitionFrequency = repetitionFrequency;
    this.repetitionEnd = repetitionEnd;
  }

  public LocalDate today(Clock clock) {
    return LocalDate.now(clock.withZone(User.zoneOf(timeZone)));
  }

  public List<LocalDate> getRepeatingDates(LocalDate limit) {
    List<LocalDate> dates = new ArrayList<>();
    for (int index = 0; ; index++) {
      LocalDate date = repetitionFrequency.getNthDate(startDate, index);
      if (date.isAfter(limit) || !repetitionEnd.allows(index, date)) {
        return dates;
      }
      dates.add(date);
    }
  }

  public boolean hasEndedBefore(LocalDate date) {
    return repetitionEnd.hasEndedBefore(date, startDate, repetitionFrequency);
  }

  public boolean isDueBy(LocalDate today) {
    LocalDate after = lastOccurrenceDate == null ? startDate.minusDays(1) : lastOccurrenceDate;
    return nextDateAfter(after).filter(date -> !date.isAfter(today)).isPresent();
  }

  public Optional<LocalDate> nextDateAfter(LocalDate day) {
    for (int index = 0; ; index++) {
      LocalDate date = repetitionFrequency.getNthDate(startDate, index);
      if (!repetitionEnd.allows(index, date)) {
        return Optional.empty();
      }
      if (date.isAfter(day)) {
        return Optional.of(date);
      }
    }
  }

  public RepetitionDTO toDTO(LocalDate today) {
    return new RepetitionDTO(
        id,
        startDate,
        new RepetitionFrequencyDTO(
            repetitionFrequency.getFrequency(), repetitionFrequency.getValue()),
        new RepetitionEndDTO(repetitionEnd.type(), repetitionEnd.endDate(), repetitionEnd.count()),
        transaction.toRecurringDTO(),
        hasEndedBefore(today),
        nextDateAfter(today).orElse(null));
  }
}
