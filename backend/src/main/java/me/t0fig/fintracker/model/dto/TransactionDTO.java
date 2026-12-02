package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;

public record TransactionDTO(
    Long id,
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
    List<@Size(max = 255, message = "Tag name must be at most 255 characters!") String> tags,
    LocalDate date) {

  public Transaction toTransaction(LocalDate today) {
    if (payee == null || payee.isBlank()) {
      throw new InvalidInputException("Transaction name (payee) is not provided!");
    }
    BigDecimal money = amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    if (money == null || money.signum() <= 0) {
      throw new InvalidInputException(
          "Transaction amount is not provided or is invalid (it should be greater than 0)!");
    }
    Set<Tag> tagSet =
        tags == null
            ? new LinkedHashSet<>()
            : tags.stream()
                .filter(tag -> tag != null && !tag.isBlank())
                .map(String::strip)
                .distinct()
                .map(Tag::new)
                .collect(Collectors.toCollection(LinkedHashSet::new));

    return Transaction.builder()
        .payee(payee)
        .type(type == null ? TransactionType.EXPENSE : type)
        .category(categoryId == null ? null : Category.reference(categoryId))
        .amount(money)
        .date(date == null ? today : date)
        .memo(memo == null ? "" : memo)
        .tags(tagSet)
        .build();
  }
}
