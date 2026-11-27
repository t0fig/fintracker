package me.t0fig.fintracker.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;

public record RepetitionFrequencyDTO(
    @Schema(allowableValues = {"daily", "weekly", "monthly", "yearly"}) String type,
    @Max(value = 1000, message = "Repetition frequency value must be at most 1000!")
        Integer value) {}
