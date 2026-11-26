package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import java.time.LocalDate;

public record RepetitionEndDTO(
    @JsonProperty("ending_type") String type,
    @JsonProperty("ending_date") LocalDate date,
    @Max(value = 10000, message = "Repetition count must be at most 10000!") Integer count) {}
