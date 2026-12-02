package me.t0fig.fintracker.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TransactionWriterIT extends AbstractPostgresIT {

  @Autowired private UserRepository userRepository;
  @Autowired private TransactionWriter transactionWriter;

  @Test
  void consecutiveInsertsTakeConsecutiveIds() {
    User user = userRepository.save(new User("writer-ids", "kc-writer-ids"));
    Long accountId = user.getAccounts().getFirst().getId();

    Long first = transactionWriter.insert(accountId, transaction("coffee"), Map.of());
    Long second = transactionWriter.insert(accountId, transaction("tea"), Map.of());

    assertThat(second - first).isEqualTo(1);
    assertThat(
            transactionWriter.insertAll(
                accountId, List.of(transaction("bread"), transaction("milk")), Map.of()))
        .containsExactly(second + 1, second + 2);
  }

  private static Transaction transaction(String payee) {
    return Transaction.builder()
        .payee(payee)
        .type(TransactionType.EXPENSE)
        .amount(new BigDecimal("1.00"))
        .date(LocalDate.of(2026, 1, 1))
        .memo("")
        .build();
  }
}
