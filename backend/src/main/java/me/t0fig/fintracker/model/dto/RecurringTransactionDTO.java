package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;

public record RecurringTransactionDTO(
    @Size(max = 255, message = "Transaction name (payee) must be at most 255 characters!")
        String payee,
    @Size(max = 255, message = "Transaction note (memo) must be at most 255 characters!")
        String memo,
    TransactionType type,
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId,
    @DecimalMax(
            value = Transaction.MAX_AMOUNT,
            inclusive = false,
            message = "Transaction amount must be less than " + Transaction.MAX_AMOUNT + "!")
        BigDecimal amount,
    List<@Size(max = 255, message = "Tag name must be at most 255 characters!") String> tags) {

  public Transaction toTransaction(LocalDate startDate) {
    return new TransactionDTO(null, payee, memo, type, categoryId, amount, tags, startDate)
        .toTransaction(startDate);
  }
}
