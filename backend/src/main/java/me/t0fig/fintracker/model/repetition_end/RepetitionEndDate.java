package me.t0fig.fintracker.model.repetition_end;

import com.fasterxml.jackson.annotation.JsonFormat;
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
public class RepetitionEndDate extends RepetitionEnd {

  @JsonFormat(pattern = "dd.MM.yyyy")
  private LocalDate endDate;

  public RepetitionEndDate(LocalDate endDate) {
    this.endDate = endDate;
  }

  @Override
  @Transient
  public boolean isEndReached(List<LocalDate> dates) {
    LocalDate lastDate = dates.get(dates.size() - 1);
    return lastDate.isAfter(endDate);
  }

  @Override
  public Object getValue() {
    return endDate;
  }
}
