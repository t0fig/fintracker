package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagDTO(
    Long id,
    @NotBlank(message = "Tag name is not provided!")
        @Size(max = 255, message = "Tag name must be at most 255 characters!")
        String name) {}
