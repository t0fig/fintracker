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
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TagRepository;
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
  @Mock private AccountRepository accountRepository;
  @Mock private TagRepository tagRepository;

  private TransactionService service;
  private Account account;

  @BeforeEach
  void setUp() {
    service = new TransactionService(transactionRepository, accountRepository, tagRepository);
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
    return service.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
        account,
        start,
        end,
        category,
        tags,
        min == null ? null : me.t0fig.fintracker.Money.money(min),
        max == null ? null : me.t0fig.fintracker.Money.money(max));
  }

  @Test
  void anUnknownCategoryIdIsRejected() {
    assertThatThrownBy(() -> filter(null, null, 7, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid categoryId");
  }

  @Test
  void getByIdAndAccountDelegatesToTheScopedQuery() {
    Transaction expected = transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    when(transactionRepository.findByIdAndAccount(1L, account))
        .thenReturn(java.util.Optional.of(expected));

    assertThat(service.getByIdAndAccount(1L, account)).contains(expected);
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
  void addingATransactionReusesAnExistingTagOnTheAccount() {
    Tag existing = new Tag("food");
    existing.setId(5L);
    Transaction incoming =
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food");
    when(transactionRepository.save(incoming)).thenReturn(incoming);
    when(tagRepository.findByNameAndAccount("food", account))
        .thenReturn(java.util.Optional.of(existing));

    service.add(account, incoming);

    assertThat(incoming.getTags()).containsExactly(existing);
    assertThat(account.getTags()).isEmpty();
  }

  @Test
  void addingATransactionCreatesAnUnknownTag() {
    Transaction incoming =
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "newtag");
    when(transactionRepository.save(incoming)).thenReturn(incoming);
    when(tagRepository.findByNameAndAccount("newtag", account))
        .thenReturn(java.util.Optional.empty());
    when(tagRepository.save(org.mockito.ArgumentMatchers.any(Tag.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    service.add(account, incoming);

    assertThat(account.getTags()).extracting(Tag::getName).containsExactly("newtag");
    assertThat(incoming.getTags()).extracting(Tag::getName).containsExactly("newtag");
  }

  @Test
  void deletingATransactionDetachesItsTags() {
    Tag tag = new Tag("food");
    tag.setId(5L);
    Transaction stored = transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1));
    stored.setId(1L);
    stored.addTag(tag);
    account.addTransaction(stored);
    when(transactionRepository.findByIdAndAccount(1L, account))
        .thenReturn(java.util.Optional.of(stored));

    service.deleteTransactionByIdAndAccount(1L, account);

    assertThat(stored.getTags()).isEmpty();
    assertThat(tag.getTransactions()).isEmpty();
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
