package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;

public record TransactionDTO(
    Long id,
    String name,
    String description,
    @JsonProperty("category") Integer categoryId,
    BigDecimal amount,
    List<String> tags,
    @JsonFormat(pattern = "dd.MM.yyyy") LocalDate date) {

  public Transaction toTransaction() {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Transaction name is not provided!");
    }
    BigDecimal money = amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    if (money == null || money.signum() <= 0) {
      throw new IllegalArgumentException(
          "Transaction amount is not provided or is invalid (it should be greater than " + "0)!");
    }
    Category category =
        (categoryId == null || categoryId < 0 || categoryId > 1)
            ? Category.EXPENSE
            : Category.fromId(categoryId);
    Set<Tag> tags = new HashSet<>();
    List<String> tagNames = this.tags();
    if (tagNames != null) {
      tagNames.stream().filter(t -> t != null && !t.isBlank()).map(Tag::new).forEach(tags::add);
    }

    return Transaction.builder()
        .name(name)
        .category(category)
        .amount(money)
        .date(date == null ? LocalDate.now() : date)
        .description(description == null ? "" : description)
        .tags(tags)
        .build();
  }
}
