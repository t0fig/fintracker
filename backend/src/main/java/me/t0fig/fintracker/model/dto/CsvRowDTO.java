package me.t0fig.fintracker.model.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.dto.validation.Amount;
import me.t0fig.fintracker.model.dto.validation.CategoryName;
import me.t0fig.fintracker.model.dto.validation.Memo;
import me.t0fig.fintracker.model.dto.validation.Payee;
import me.t0fig.fintracker.model.dto.validation.TagName;

public record CsvRowDTO(
    LocalDate date,
    @Payee String payee,
    TransactionType type,
    @CategoryName String category,
    @Amount BigDecimal amount,
    List<@TagName String> tags,
    @Memo String memo) {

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
