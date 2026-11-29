package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.model.TransactionType;

public record BankCheckRowDTO(
    LocalDate date,
    String payee,
    String memo,
    BigDecimal amount,
    TransactionType type,
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId,
    PlannedRow.Status status) {}
