package me.t0fig.fintracker.model.repetition_frequency;

import lombok.Getter;

@Getter
public enum RepetitionFrequencyType {
  DAYS("daily"),
  WEEKS("weekly"),
  MONTHS("monthly"),
  YEARS("yearly");

  private final String frequency;

  RepetitionFrequencyType(String frequency) {
    this.frequency = frequency;
  }
}
