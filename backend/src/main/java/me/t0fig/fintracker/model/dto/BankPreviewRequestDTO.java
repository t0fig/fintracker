package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BankPreviewRequestDTO(
    @NotNull(message = "The file content is missing!")
        @Size(max = BankImportRequestDTO.MAX_CONTENT, message = "The file is larger than 1 MB!")
        String content,
    String separator) {}
