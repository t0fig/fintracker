package me.t0fig.fintracker.model;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import me.t0fig.fintracker.model.dto.RecurringTransactionDTO;
import me.t0fig.fintracker.model.dto.TransactionDTO;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

  private Long id;

  private Category category;

  @NonNull @Builder.Default private Set<Tag> tags = new LinkedHashSet<>();

  @NonNull private LocalDate date;

  @NonNull
  @NotBlank(message = "Transaction name (payee) is not provided!")
  @Size(max = 255, message = "Transaction name (payee) must be at most 255 characters!")
  private String payee;

  @NonNull @Builder.Default private TransactionType type = TransactionType.EXPENSE;

  @NonNull
  @DecimalMin(
      value = "0",
      inclusive = false,
      message = "Transaction amount must be greater than 0!")
  @DecimalMax(
      value = "100000000000000000",
      inclusive = false,
      message = "Transaction amount must be less than 100000000000000000!")
  private BigDecimal amount;

  @NonNull
  @Builder.Default
  @Size(max = 255, message = "Transaction note (memo) must be at most 255 characters!")
  private String memo = "";

  public void applyFrom(Transaction changes) {
    payee = changes.payee;
    type = changes.type;
    amount = changes.amount;
    date = changes.date;
    memo = changes.memo;
  }

  public Transaction occurrenceOn(LocalDate occurrenceDate) {
    return Transaction.builder()
        .payee(payee)
        .type(type)
        .category(category)
        .amount(amount)
        .date(occurrenceDate)
        .memo(memo)
        .tags(new LinkedHashSet<>(tags))
        .build();
  }

  public String matchKey() {
    return matchKey(date, payee, amount, type);
  }

  public static String matchKey(
      LocalDate date, String payee, BigDecimal amount, TransactionType type) {
    return date
        + "|"
        + payee.strip().toLowerCase(Locale.ROOT)
        + "|"
        + amount.toPlainString()
        + "|"
        + type;
  }

  public TransactionDTO toDTO() {
    return new TransactionDTO(
        id,
        payee,
        memo,
        type,
        category == null ? null : category.getId(),
        amount,
        tags.stream().map(Tag::getName).toList(),
        date);
  }

  public RecurringTransactionDTO toRecurringDTO() {
    return new RecurringTransactionDTO(
        payee,
        memo,
        type,
        category == null ? null : category.getId(),
        amount,
        tags.stream().map(Tag::getName).toList());
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof Transaction)) {
      return false;
    }
    return id != null && id.equals(((Transaction) o).getId());
  }

  @Override
  public int hashCode() {
    return getClass().hashCode();
  }
}
