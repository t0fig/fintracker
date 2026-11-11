package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.Entity;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.util.List;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndNever extends RepetitionEnd {

  @Override
  @Transient
  public boolean isEndReached(List<LocalDate> dates) {
    return false;
  }

  @Override
  public Object getValue() {
    return null;
  }
}
