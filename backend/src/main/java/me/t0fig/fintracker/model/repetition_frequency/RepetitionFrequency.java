package me.t0fig.fintracker.model.repetition_frequency;

import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "type")
@NoArgsConstructor
@Data
public abstract class RepetitionFrequency {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Integer id;

  @Positive(message = "Repetition frequency value must be at least 1!")
  private Integer value;

  private String frequency;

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

  public abstract LocalDate getNthDate(LocalDate startDate, int n);
}
