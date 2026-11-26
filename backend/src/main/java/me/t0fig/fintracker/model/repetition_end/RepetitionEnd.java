package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import java.time.LocalDate;
import lombok.NoArgsConstructor;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequency;

@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "type")
@NoArgsConstructor
public abstract class RepetitionEnd {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Integer id;

  public abstract boolean allows(int index, LocalDate date);

  public abstract boolean hasEndedBefore(
      LocalDate date, LocalDate start, RepetitionFrequency frequency);
}
