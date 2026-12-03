package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BankPreviewRequestDTO(
    @NotNull(message = "The file content is missing!")
        @Size(max = BankImportRequestDTO.MAX_CONTENT, message = "The file is larger than 1 MB!")
        String content,
    String separator,
    @JsonProperty("header_row")
        @Schema(types = {"integer", "null"})
        @Min(value = 1, message = "The header line must be 1 or more!")
        Integer headerRow,
    @JsonProperty("use_saved") @Schema(types = {"boolean", "null"}) Boolean useSaved) {}
