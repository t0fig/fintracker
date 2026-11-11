package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import java.time.LocalDate;
import java.util.List;
import lombok.NoArgsConstructor;

@Entity
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "type")
@NoArgsConstructor
public abstract class RepetitionEnd {

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Integer id;

  public abstract boolean isEndReached(List<LocalDate> dates);

  public abstract Object getValue();
}
