package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.validation.Amount;
import me.t0fig.fintracker.model.dto.validation.Memo;
import me.t0fig.fintracker.model.dto.validation.Payee;
import me.t0fig.fintracker.model.dto.validation.TagName;

public record TransactionDTO(
    Long id,
    @Payee String payee,
    @Memo String memo,
    TransactionType type,
    @JsonProperty("category_id")
        @Schema(
            types = {"integer", "null"},
            format = "int64")
        Long categoryId,
    @Amount BigDecimal amount,
    List<@TagName String> tags,
    LocalDate date) {

  public Transaction toTransaction(LocalDate today) {
    return Transaction.builder()
        .payee(payee)
        .type(type == null ? TransactionType.EXPENSE : type)
        .category(categoryId == null ? null : Category.reference(categoryId))
        .amount(amount.setScale(2, RoundingMode.HALF_UP))
        .date(date == null ? today : date)
        .memo(memo == null ? "" : memo)
        .tags(TagNames.toTags(tags))
        .build();
  }
}
