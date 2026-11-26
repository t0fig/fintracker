package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

  private static final int INCOME = Category.INCOME.getCategoryId();
  private static final int EXPENSE = Category.EXPENSE.getCategoryId();

  @Mock private TransactionRepository transactionRepository;
  @Mock private TagService tagService;

  private TransactionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new TransactionService(transactionRepository, tagService);
    account = new Account("main");
  }

  private static Transaction transaction(
      String name, Category category, double amount, LocalDate date, String... tagNames) {
    return Transaction.builder()
        .name(name)
        .category(category)
        .amount(me.t0fig.fintracker.Money.money(amount))
        .date(date)
        .tags(
            java.util.Arrays.stream(tagNames)
                .map(Tag::new)
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new)))
        .build();
  }

  private List<Transaction> filter(
      LocalDate start, LocalDate end, Integer category, List<String> tags, Double min, Double max) {
    return service.list(
        account,
        me.t0fig.fintracker.model.TransactionFilter.of(
            start,
            end,
            category,
            tags,
            min == null ? null : me.t0fig.fintracker.Money.money(min),
            max == null ? null : me.t0fig.fintracker.Money.money(max)));
  }

  @Test
  void anUnknownCategoryIdIsRejected() {
    assertThatThrownBy(() -> filter(null, null, 7, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid category");
  }

  @Test
  void getByIdAndAccountDelegatesToTheScopedQuery() {
    Transaction expected = transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    when(transactionRepository.findByIdAndAccount(1L, account))
        .thenReturn(java.util.Optional.of(expected));

    assertThat(service.getByIdAndAccount(1L, account)).isSameAs(expected);
  }

  @Test
  void updatingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionRepository.findByIdAndAccount(99L, account))
        .thenReturn(java.util.Optional.empty());

    assertThatThrownBy(
            () ->
                service.updateByIdAndAccount(
                    99L,
                    account,
                    transaction("x", Category.EXPENSE, 1.0, LocalDate.of(2026, 1, 1))))
        .isInstanceOf(me.t0fig.fintracker.exception.NotFoundException.class)
        .hasMessageContaining("99");
  }

  @Test
  void addingATransactionResolvesItsTagsAndAttachesItToTheAccount() {
    Transaction incoming =
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food");
    Tag food = new Tag("food");
    when(tagService.resolve(account, incoming.getTags()))
        .thenReturn(new java.util.LinkedHashSet<>(List.of(food)));
    when(transactionRepository.save(incoming)).thenReturn(incoming);

    service.add(account, incoming);

    assertThat(incoming.getTags()).containsExactly(food);
    assertThat(account.getTransactions()).containsExactly(incoming);
  }

  @Test
  void updatingAppliesTheChangesToTheStoredTransaction() {
    Transaction stored = transaction("old", Category.EXPENSE, 1.0, LocalDate.of(2026, 1, 1));
    when(transactionRepository.findByIdAndAccount(1L, account))
        .thenReturn(java.util.Optional.of(stored));
    Transaction changes = transaction("new", Category.INCOME, 2.0, LocalDate.of(2026, 2, 2));

    service.updateByIdAndAccount(1L, account, changes);

    assertThat(stored.getName()).isEqualTo("new");
    assertThat(stored.getCategory()).isEqualTo(Category.INCOME);
    assertThat(stored.getAmount()).isEqualTo(me.t0fig.fintracker.Money.money(2.0));
    assertThat(stored.getDate()).isEqualTo(LocalDate.of(2026, 2, 2));
    org.mockito.Mockito.verify(transactionRepository, org.mockito.Mockito.never())
        .save(org.mockito.ArgumentMatchers.any());
  }

  @Test
  void deletingATransactionRemovesItFromTheAccount() {
    Transaction stored = transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    stored.setId(1L);
    account.addTransaction(stored);
    when(transactionRepository.findByIdAndAccount(1L, account))
        .thenReturn(java.util.Optional.of(stored));

    service.deleteTransactionByIdAndAccount(1L, account);

    assertThat(account.getTransactions()).doesNotContain(stored);
  }

  @Test
  void deletingAnUnknownTransactionIsReportedAsNotFound() {
    when(transactionRepository.findByIdAndAccount(99L, account))
        .thenReturn(java.util.Optional.empty());

    assertThatThrownBy(() -> service.deleteTransactionByIdAndAccount(99L, account))
        .isInstanceOf(me.t0fig.fintracker.exception.NotFoundException.class);
  }
}
