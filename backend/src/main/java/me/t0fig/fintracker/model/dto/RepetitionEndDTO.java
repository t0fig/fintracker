package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import java.time.LocalDate;

public record RepetitionEndDTO(
    @JsonProperty("ending_type") @Schema(allowableValues = {"never", "count", "date"}) String type,
    @JsonProperty("ending_date")
        @Schema(
            types = {"string", "null"},
            format = "date")
        LocalDate date,
    @Max(value = 10000, message = "Repetition count must be at most 10000!")
        @Schema(
            types = {"integer", "null"},
            format = "int32")
        Integer count) {}
