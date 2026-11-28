package me.t0fig.fintracker.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Optional;

public enum BankDateFormat {
  DAY_MONTH_YEAR_DOT("dd.MM.uuuu"),
  ISO("uuuu-MM-dd"),
  DAY_MONTH_YEAR_SLASH("dd/MM/uuuu"),
  MONTH_DAY_YEAR_SLASH("MM/dd/uuuu"),
  DAY_MONTH_YEAR_DASH("dd-MM-uuuu");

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
