package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CategoryOrderDTO(
    @NotEmpty(message = "No categories are given!")
        List<@NotNull(message = "A category id is missing!") Long> ids) {}
