package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record CategoryTotalDTO(
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId,
    BigDecimal amount) {}
