package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TimeZoneDTO(
    @JsonProperty("time_zone")
        @Schema(example = "Europe/Berlin")
        @NotBlank(message = "Time zone is not provided!")
        @Size(max = 64, message = "Time zone must be at most 64 characters!")
        String timeZone) {}
