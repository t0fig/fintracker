package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import me.t0fig.fintracker.Money;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

  @Mock private TransactionRepository transactionRepository;
  @Mock private TransactionQueries transactionQueries;
  @Mock private TagService tagService;
  @Mock private CategoryService categoryService;

  private TransactionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service =
        new TransactionService(
            transactionRepository, transactionQueries, tagService, categoryService);
    account = new Account("main");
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
    when(transactionRepository.findByIdAndAccount(1L, account)).thenReturn(Optional.of(expected));

    assertThat(service.getByIdAndAccount(1L, account)).isSameAs(expected);
  }

  @Test
  void updatingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionRepository.findByIdAndAccount(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() ->
            service.updateByIdAndAccount(
                99L,
                account,
                transaction("x", TransactionType.EXPENSE, 1.0, LocalDate.of(2026, 1, 1))))
        .isInstanceOf(NotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void addingATransactionResolvesItsTagsAndAttachesItToTheAccount() {
    Transaction incoming =
        transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food");
    Tag food = new Tag("food");
    when(tagService.resolve(account, incoming.getTags()))
        .thenReturn(new LinkedHashSet<>(List.of(food)));
    when(transactionRepository.save(incoming)).thenReturn(incoming);

    service.add(account, incoming);

    assertThat(incoming.getTags()).containsExactly(food);
    assertThat(account.getTransactions()).containsExactly(incoming);
  }

  @Test
  void updatingAppliesTheChangesToTheStoredTransaction() {
    Transaction stored = transaction("old", TransactionType.EXPENSE, 1.0, LocalDate.of(2026, 1, 1));
    when(transactionRepository.findByIdAndAccount(1L, account)).thenReturn(Optional.of(stored));
    Transaction changes = transaction("new", TransactionType.INCOME, 2.0, LocalDate.of(2026, 2, 2));

    service.updateByIdAndAccount(1L, account, changes);

    assertThat(stored.getPayee()).isEqualTo("new");
    assertThat(stored.getType()).isEqualTo(TransactionType.INCOME);
    assertThat(stored.getAmount()).isEqualTo(Money.money(2.0));
    assertThat(stored.getDate()).isEqualTo(LocalDate.of(2026, 2, 2));
    Mockito.verify(transactionRepository, Mockito.never()).save(ArgumentMatchers.any());
  }

  @Test
  void deletingATransactionRemovesItFromTheAccount() {
    Transaction stored = transaction("a", TransactionType.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    stored.setId(1L);
    account.addTransaction(stored);
    when(transactionRepository.findByIdAndAccount(1L, account)).thenReturn(Optional.of(stored));

    service.deleteTransactionByIdAndAccount(1L, account);

    assertThat(account.getTransactions()).doesNotContain(stored);
  }

  @Test
  void deletingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionRepository.findByIdAndAccount(99L, account)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteTransactionByIdAndAccount(99L, account))
        .isInstanceOf(NotFoundException.class);
  }
}
