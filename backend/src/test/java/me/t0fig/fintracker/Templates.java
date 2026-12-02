package me.t0fig.fintracker;

import java.util.LinkedHashSet;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Transaction;

public final class Templates {

  private Templates() {}

  public static RecurringTemplate from(Transaction transaction) {
    return RecurringTemplate.builder()
        .payee(transaction.getPayee())
        .memo(transaction.getMemo())
        .type(transaction.getType())
        .category(transaction.getCategory())
        .amount(transaction.getAmount())
        .tags(new LinkedHashSet<>(transaction.getTags()))
        .build();
  }
}
