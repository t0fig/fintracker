package me.t0fig.fintracker.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class TransactionTest {

  @Test
  void removeTagsAcceptsTheTransactionsOwnTagSet() {
    Transaction transaction =
        Transaction.builder()
            .name("groceries")
            .category(Category.EXPENSE)
            .amount(BigDecimal.ONE)
            .date(LocalDate.of(2026, 1, 1))
            .build();
    Tag food = new Tag("food");
    Tag weekly = new Tag("weekly");
    transaction.addTag(food);
    transaction.addTag(weekly);

    transaction.removeTags(transaction.getTags());

    assertThat(transaction.getTags()).isEmpty();
    assertThat(food.getTransactions()).isEmpty();
    assertThat(weekly.getTransactions()).isEmpty();
  }
}
