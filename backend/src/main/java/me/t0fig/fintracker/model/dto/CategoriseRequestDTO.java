package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import me.t0fig.fintracker.service.TransactionService;

public record CategoriseRequestDTO(
    @NotEmpty(message = "No transactions are given!")
        @Size(
            max = TransactionService.MAX_PAGE_SIZE,
            message = "At most 500 transactions can be categorised at once!")
        List<@NotNull(message = "A transaction id is missing!") Long> ids,
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId) {}
