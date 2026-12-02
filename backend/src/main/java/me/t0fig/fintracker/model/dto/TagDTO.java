package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import me.t0fig.fintracker.model.dto.validation.TagName;

public record TagDTO(
    Long id,
    @NotBlank(message = "Tag name is not provided!") @TagName String name,
    @JsonProperty("transaction_count")
        @Schema(
            types = {"integer", "null"},
            format = "int64",
            accessMode = Schema.AccessMode.READ_ONLY)
        Long transactionCount,
    @JsonProperty("recurring_count")
        @Schema(
            types = {"integer", "null"},
            format = "int64",
            accessMode = Schema.AccessMode.READ_ONLY)
        Long recurringCount) {}
