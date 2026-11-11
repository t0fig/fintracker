package me.t0fig.fintracker.model.repetition_end;

import jakarta.persistence.Entity;
import jakarta.persistence.Transient;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Entity
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RepetitionEndAfterXTimes extends RepetitionEnd {

  private int times;

  public RepetitionEndAfterXTimes(int times) {
    this.times = times;
  }

  @Override
  @Transient
  public boolean isEndReached(List<LocalDate> dates) {
    return dates.size() - 1 > times;
  }

  @Override
  public Object getValue() {
    return times;
  }
}
