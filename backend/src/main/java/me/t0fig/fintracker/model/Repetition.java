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
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import me.t0fig.fintracker.model.dto.RepetitionDTO;
import me.t0fig.fintracker.model.dto.RepetitionEndDTO;
import me.t0fig.fintracker.model.dto.RepetitionFrequencyDTO;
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

  @Version private Long version;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "account_id")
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
        repetitionFrequencyToDTO(repetitionFrequency),
        repetitionEndToDTO(repetitionEnd),
        transaction.toDTO(),
        hasEndedBefore(today),
        nextDateAfter(today).orElse(null));
  }

  private RepetitionFrequencyDTO repetitionFrequencyToDTO(RepetitionFrequency repetitionFrequency) {
    return new RepetitionFrequencyDTO(
        repetitionFrequency.getFrequency(), repetitionFrequency.getValue());
  }

  private RepetitionEndDTO repetitionEndToDTO(RepetitionEnd repetitionEnd) {
    return switch (repetitionEnd) {
      case RepetitionEndNever ignored -> new RepetitionEndDTO("never", null, null);
      case RepetitionEndDate date -> new RepetitionEndDTO("date", date.getEndDate(), null);
      case RepetitionEndAfterXTimes count -> new RepetitionEndDTO("count", null, count.getTimes());
      default ->
          throw new IllegalStateException(
              String.format("Unexpected value for repetition end: %s!", repetitionEnd));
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
