package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.AccountLocks;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.TransactionWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Delegation and checks; what reaches Postgres is covered by UpdatePathsIT and TransactionQueryIT.
@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

  @Mock private TransactionQueries transactionQueries;
  @Mock private TransactionWriter transactionWriter;
  @Mock private TagService tagService;
  @Mock private CategoryService categoryService;
  @Mock private AccountLocks accountLocks;

  private TransactionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new TransactionService(
            transactionQueries,
            transactionWriter,
            tagService,
            categoryService,
            accountLocks,
            Validation.buildDefaultValidatorFactory().getValidator());
    account = new Account("main");
    account.setId(3L);
  }

  private static Transaction transaction(
      String name, TransactionType type, double amount, LocalDate date, String... tagNames) {
    return Transaction.builder()
        .payee(name)
        .type(type)
        .amount(Money.money(amount))
        .date(date)
        .tags(
            Arrays.stream(tagNames)
                .map(Tag::new)
                .collect(Collectors.toCollection(LinkedHashSet::new)))
        .build();
  }

  @Test
  void monthlyTotalsAreBoundedToTwoYears() {
    assertThatThrownBy(() -> service.monthlyTotals(account, YearMonth.of(2026, 11), 0))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Months must be between 1 and 24!");
    assertThatThrownBy(() -> service.monthlyTotals(account, YearMonth.of(2026, 11), 25))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void anOverlongSearchIsRejected() {
    assertThatThrownBy(
            () -> TransactionFilter.of(null, null, null, null, null, null, null, "x".repeat(256)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Search text must be at most 255 characters!");
  }

  @Test
  void getByIdAndAccountDelegatesToTheScopedQuery() {
    Transaction expected =
        transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    when(transactionQueries.byId(1L, account)).thenReturn(Optional.of(expected));

    assertThat(service.getByIdAndAccount(1L, account)).isSameAs(expected);
  }

  @Test
  void addingATransactionWritesItWithItsResolvedTags() {
    Transaction incoming =
        transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food");
    when(tagService.resolve(3L, incoming.getTags())).thenReturn(Map.of("food", 8L));
    when(transactionWriter.insert(3L, incoming, Map.of("food", 8L))).thenReturn(5L);

    assertThat(service.add(account, incoming)).isEqualTo(5L);
    verify(categoryService).resolve(account, incoming);
  }

  @Test
  void anInvalidTransactionIsRefusedBeforeAnythingIsWritten() {
    Transaction blank = transaction(" ", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));

    assertThatThrownBy(() -> service.addAll(account, List.of(blank)))
        .isInstanceOf(ConstraintViolationException.class)
        .hasMessageContaining("Transaction name (payee) is not provided!");
    verify(transactionWriter, never()).insertAll(any(), any(), any());
  }

  @Test
  void updatingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionQueries.byId(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() ->
            service.updateByIdAndAccount(
                99L,
                account,
                transaction("x", TransactionType.EXPENSE, 1.0, LocalDate.of(2026, 1, 1))))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("99");
    verify(transactionWriter, never()).update(any(), any(), any());
  }

  @Test
  void deletingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionQueries.byId(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteTransactionByIdAndAccount(99L, account))
        .isInstanceOf(NotFoundException.class);
    verify(transactionWriter, never()).delete(any());
  }
}
