package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.NotNull;

public record CurrentAccountDTO(@NotNull(message = "Account id is not provided!") Long id) {}
