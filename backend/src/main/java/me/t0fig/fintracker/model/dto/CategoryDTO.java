package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.dto.validation.CategoryName;

public record CategoryDTO(
    Long id,
    @NotBlank(message = "Category name is not provided!") @CategoryName String name,
    @NotBlank(message = "Category group is not provided!")
        @Size(max = 255, message = "Category group must be at most 255 characters!")
        String group,
    @NotNull(message = "Category kind is not provided!") CategoryKind kind,
    @NotNull(message = "Category color is not provided!") CategoryColor color,
    @NotBlank(message = "Category icon is not provided!")
        @Size(
            max = Category.MAX_ICON_LENGTH,
            message = "Category icon must be at most 16 characters!")
        String icon,
    @PositiveOrZero(message = "Category position must not be negative!") Integer position,
    @JsonProperty("monthly_limit")
        @Schema(types = {"number", "null"})
        @DecimalMin(value = "0.005", message = "Monthly limit must be greater than 0!")
        @DecimalMax(
            value = Transaction.MAX_AMOUNT_UNROUNDED,
            inclusive = false,
            message = "Monthly limit must be less than " + Transaction.MAX_AMOUNT + "!")
        BigDecimal monthlyLimit) {

  public Category toCategory() {
    if (monthlyLimit != null && kind != CategoryKind.EXPENSE) {
      throw new InvalidInputException("Only a spending category can have a monthly limit!");
    }
    Category category =
        new Category(name.strip(), group.strip(), kind, color, icon.strip(), position);
    category.setMonthlyLimit(
        monthlyLimit == null ? null : monthlyLimit.setScale(2, RoundingMode.HALF_UP));
    return category;
  }
}
