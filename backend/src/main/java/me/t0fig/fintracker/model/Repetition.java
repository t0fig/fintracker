package me.t0fig.fintracker.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.RepeatingEndDTO;
import me.t0fig.fintracker.model.dto.RepeatingModifierDTO;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.model.repetition_end.RepetitionEnd;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndAfterXTimes;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndDate;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Data
@NoArgsConstructor
@Entity
@Table(name = "repetitions")
@ToString(exclude = {"account"})
public class Repetition {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  private LocalDate startDate;

  private LocalDate lastOccurrenceDate;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "account")
  private Account account;

  @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
  private RepetitionFrequency repetitionFrequency;

  @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
  private RepetitionEnd repetitionEnd;

  @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
  private Transaction transaction;

  public Repetition(
      LocalDate startDate, RepetitionFrequency repetitionFrequency, RepetitionEnd repetitionEnd) {
    this.startDate = startDate;
    this.repetitionFrequency = repetitionFrequency;
    this.repetitionEnd = repetitionEnd;
  }

  public List<LocalDate> getRepeatingDates(LocalDate dateFetchLimit) {
    List<LocalDate> dates = new ArrayList<>();
    dates.add(startDate);
    while (!repetitionEnd.isEndReached(dates)) {
      LocalDate nextDate = repetitionFrequency.getNthDate(startDate, dates.size());
      if (nextDate.isAfter(dateFetchLimit)) {
        return dates;
      }
      List<LocalDate> temporaryList = new ArrayList<>(dates);
      temporaryList.add(nextDate);
      if (repetitionEnd.isEndReached(temporaryList)) {
        return dates;
      } else {
        dates.add(nextDate);
      }
    }
    return dates;
  }

  public boolean hasEndedBefore(LocalDate date) {
    if (repetitionEnd instanceof RepetitionEndNever) {
      return false;
    }
    if (repetitionEnd instanceof RepetitionEndDate) {
      final LocalDate endDate = (LocalDate) repetitionEnd.getValue();
      return endDate.isBefore(date);
    }
    if (repetitionEnd instanceof RepetitionEndAfterXTimes) {
      final List<LocalDate> repeatingDates = getRepeatingDates(LocalDate.of(3000, 1, 1));
      final LocalDate lastDate = repeatingDates.getLast();

      return lastDate.isBefore(date);
    }
    throw new RuntimeException(
        String.format("Unexpected value for repetition end: %s !", repetitionEnd));
  }

  public RepetitionDTO toDTO() {
    return new RepetitionDTO(
        id,
        startDate,
        repetitionFrequencyToDTO(repetitionFrequency),
        repetitionEndToDTO(repetitionEnd),
        transaction.toDTO(),
        this.hasEndedBefore(LocalDate.now()));
  }

  private RepeatingModifierDTO repetitionFrequencyToDTO(RepetitionFrequency repetitionFrequency) {
    return new RepeatingModifierDTO(
        repetitionFrequency.getFrequency(), repetitionFrequency.getValue());
  }

  private RepeatingEndDTO repetitionEndToDTO(RepetitionEnd repetitionEnd) {
    return switch (repetitionEnd) {
      case RepetitionEndNever ignored -> new RepeatingEndDTO("never", null, null);
      case RepetitionEndDate date -> new RepeatingEndDTO("date", date.getEndDate(), null);
      case RepetitionEndAfterXTimes count -> new RepeatingEndDTO("count", null, count.getTimes());
      default ->
          throw new RuntimeException(
              String.format("Unexpected value for repetition end: %s !", repetitionEnd));
    };
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Repetition)) {
      return false;
    }
    return id != null && id.equals(((Repetition) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
