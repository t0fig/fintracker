package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record RepeatingEndDTO(
    @JsonProperty("ending_type") String type,
    @JsonProperty("ending_date") LocalDate date,
    Integer count) {}
