package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AccountDTO(
    Long id,
    @NotBlank(message = "Account name is not provided!")
        @Size(max = 255, message = "Account name must be at most 255 characters!")
        String name,
    @Pattern(regexp = "[A-Z]{3}", message = "Account currency must be a 3-letter ISO code!")
        String currency) {}
