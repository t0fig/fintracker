package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.validation.Amount;
import me.t0fig.fintracker.model.dto.validation.Memo;
import me.t0fig.fintracker.model.dto.validation.Payee;
import me.t0fig.fintracker.model.dto.validation.TagName;

public record RecurringTransactionDTO(
    @Payee String payee,
    @Memo String memo,
    TransactionType type,
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId,
    @Amount BigDecimal amount,
    List<@TagName String> tags) {

  public Transaction toTransaction(LocalDate startDate) {
    return new TransactionDTO(null, payee, memo, type, categoryId, amount, tags, startDate)
        .toTransaction(startDate);
  }
}
