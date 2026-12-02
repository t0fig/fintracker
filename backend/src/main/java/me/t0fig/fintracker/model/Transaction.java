package me.t0fig.fintracker.model;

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

  public static final String MAX_AMOUNT = "100000000000000000";

  private Long id;

  private Category category;

  @NonNull @Builder.Default private Set<Tag> tags = new LinkedHashSet<>();

  @NonNull private LocalDate date;

  @NonNull private String payee;

  @NonNull @Builder.Default private TransactionType type = TransactionType.EXPENSE;

  @NonNull private BigDecimal amount;

  @NonNull @Builder.Default private String memo = "";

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
