package me.t0fig.fintracker.model.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BankImportRequestDTO(
    @NotNull(message = "The file content is missing!")
        @Size(max = MAX_CONTENT, message = "The file is larger than 1 MB!")
        String content,
    @NotNull(message = "The column mapping is missing!") @Valid BankMappingDTO mapping) {

  public static final int MAX_CONTENT = 1024 * 1024;
}
