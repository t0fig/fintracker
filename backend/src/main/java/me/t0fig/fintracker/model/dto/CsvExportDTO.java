package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;

public record CsvExportDTO(
    LocalDate start,
    LocalDate end,
    TransactionType type,
    @JsonProperty("category_id") List<String> categoryIds,
    List<String> tags,
    BigDecimal min,
    BigDecimal max,
    String q,
    @JsonProperty("field_separator") String fieldSeparator,
    @JsonProperty("include_header") Boolean includeHeader,
    Boolean encrypted,
    String password) {

  public TransactionFilter filter() {
    return TransactionFilter.of(start, end, type, categoryIds, tags, min, max, q);
  }

  @Override
  public String toString() {
    return String.format(
        "CsvExportDTO[filter=%s, fieldSeparator=%s, includeHeader=%s, encrypted=%s, password=%s]",
        filter(), fieldSeparator, includeHeader, encrypted, password == null ? null : "****");
  }
}
