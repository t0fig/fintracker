package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.Max;

public record RepetitionFrequencyDTO(
    String type,
    @Max(value = 1000, message = "Repetition frequency value must be at most 1000!")
        Integer value) {}
