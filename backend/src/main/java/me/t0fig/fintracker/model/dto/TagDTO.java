package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TagDTO(
    Long id,
    @NotBlank(message = "Tag name is not provided!")
        @Size(max = 255, message = "Tag name must be at most 255 characters!")
        String name,
    @JsonProperty("transaction_count")
        @Schema(
            types = {"integer", "null"},
            format = "int64",
            accessMode = Schema.AccessMode.READ_ONLY)
        Long transactionCount) {}
