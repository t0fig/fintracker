package me.t0fig.fintracker.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;
import me.t0fig.fintracker.model.dto.RecurringTransactionDTO;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecurringTemplate implements Categorised {

  @NonNull private String payee;

  @NonNull @Builder.Default private String memo = "";

  @NonNull @Builder.Default private TransactionType type = TransactionType.EXPENSE;

  private Category category;

  @NonNull private BigDecimal amount;

  @NonNull @Builder.Default private Set<Tag> tags = new LinkedHashSet<>();

  public Transaction occurrenceOn(LocalDate date) {
    return Transaction.builder()
        .payee(payee)
        .type(type)
        .category(category)
        .amount(amount)
        .date(date)
        .memo(memo)
        .tags(new LinkedHashSet<>(tags))
        .build();
  }

  public RecurringTransactionDTO toDTO() {
    return new RecurringTransactionDTO(
        payee,
        memo,
        type,
        category == null ? null : category.getId(),
        amount,
        tags.stream().map(Tag::getName).toList());
  }
}
