package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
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

public record TransactionDTO(
    Long id,
    @Size(max = 255, message = "Transaction name must be at most 255 characters!") String name,
    @Size(max = 255, message = "Transaction description must be at most 255 characters!")
        String description,
    @JsonProperty("category") Integer categoryId,
    @DecimalMax(
            value = "100000000000000000",
            inclusive = false,
            message = "Transaction amount must be less than 100000000000000000!")
        BigDecimal amount,
    List<@Size(max = 255, message = "Tag name must be at most 255 characters!") String> tags,
    LocalDate date) {

  public Transaction toTransaction(LocalDate today) {
    if (name == null || name.isBlank()) {
      throw new InvalidInputException("Transaction name is not provided!");
    }
    BigDecimal money = amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    if (money == null || money.signum() <= 0) {
      throw new InvalidInputException(
          "Transaction amount is not provided or is invalid (it should be greater than 0)!");
    }
    Category category = categoryId == null ? Category.EXPENSE : Category.fromId(categoryId);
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
        .name(name)
        .category(category)
        .amount(money)
        .date(date == null ? today : date)
        .description(description == null ? "" : description)
        .tags(tagSet)
        .build();
  }
}
