package me.t0fig.fintracker.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record MonthTotalDTO(
    @Schema(pattern = "^\\d{4}-\\d{2}$", example = "2026-11") String month,
    BigDecimal income,
    BigDecimal spending) {}
