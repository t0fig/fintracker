package me.t0fig.fintracker.model.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;

public record CsvRowDTO(
    LocalDate date,
    @NotBlank(message = "Transaction name (payee) is not provided!")
        @Size(max = 255, message = "Transaction name (payee) must be at most 255 characters!")
        String payee,
    TransactionType type,
    @Size(max = 255, message = "Category name must be at most 255 characters!") String category,
    @DecimalMin(
            value = "0",
            inclusive = false,
            message = "Transaction amount must be greater than 0!")
        @DecimalMax(
            value = Transaction.MAX_AMOUNT,
            inclusive = false,
            message = "Transaction amount must be less than " + Transaction.MAX_AMOUNT + "!")
        BigDecimal amount,
    List<@Size(max = 255, message = "Tag name must be at most 255 characters!") String> tags,
    @Size(max = 255, message = "Transaction note (memo) must be at most 255 characters!")
        String memo) {

  public Transaction toTransaction() {
    return Transaction.builder()
        .date(date)
        .payee(payee)
        .type(type)
        .category(category.isEmpty() ? null : Category.named(category))
        .amount(amount)
        .tags(tags.stream().map(Tag::new).collect(Collectors.toCollection(LinkedHashSet::new)))
        .memo(memo)
        .build();
  }
}
