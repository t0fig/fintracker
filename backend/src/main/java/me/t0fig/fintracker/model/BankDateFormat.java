package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;

public enum BankDateFormat {
  DAY_MONTH_YEAR_DOT("d.M.uuuu"),
  ISO("uuuu-M-d"),
  DAY_MONTH_YEAR_SLASH("d/M/uuuu"),
  MONTH_DAY_YEAR_SLASH("M/d/uuuu"),
  DAY_MONTH_YEAR_DASH("d-M-uuuu"),
  DAY_MONTH_SHORT_YEAR_DOT("d.M.uu"),
  DAY_MONTH_SHORT_YEAR_SLASH("d/M/uu"),
  MONTH_DAY_SHORT_YEAR_SLASH("M/d/uu"),
  DAY_MONTH_SHORT_YEAR_DASH("d-M-uu");

  private final String pattern;
  private final DateTimeFormatter formatter;

  BankDateFormat(String pattern) {
    this.pattern = pattern;
    this.formatter = DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT);
  }

  @JsonValue
  public String pattern() {
    return pattern;
  }

  public Optional<LocalDate> parse(String value) {
    try {
      return Optional.of(LocalDate.parse(value.strip(), formatter));
    } catch (DateTimeParseException e) {
      return Optional.empty();
    }
  }
}
