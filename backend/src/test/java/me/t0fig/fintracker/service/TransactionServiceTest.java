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
        .amount(amount)
        .date(date)
        .tags(
            java.util.Arrays.stream(tagNames)
                .map(Tag::new)
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new)))
        .build();
  }

  private void givenTransactions(Transaction... transactions) {
    when(transactionRepository.findAllByAccount(account)).thenReturn(List.of(transactions));
  }

  private List<Transaction> filter(
      LocalDate start, LocalDate end, Integer category, List<String> tags, Double min, Double max) {
    return service.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
        account, start, end, category, tags, min, max);
  }

  @Test
  void noCriteriaReturnsEverything() {
    givenTransactions(
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("b", Category.INCOME, 20.0, LocalDate.of(2026, 1, 2)));

    assertThat(filter(null, null, null, null, null, null)).hasSize(2);
  }

  @Test
  void resultsAreSortedByDateDescending() {
    givenTransactions(
        transaction("oldest", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("newest", Category.EXPENSE, 10.0, LocalDate.of(2026, 3, 1)),
        transaction("middle", Category.EXPENSE, 10.0, LocalDate.of(2026, 2, 1)));

    assertThat(filter(null, null, null, null, null, null))
        .extracting(Transaction::getName)
        .containsExactly("newest", "middle", "oldest");
  }

  @Test
  void categoryFilterSelectsOneCategory() {
    givenTransactions(
        transaction("spend", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("earn", Category.INCOME, 20.0, LocalDate.of(2026, 1, 2)));

    assertThat(filter(null, null, INCOME, null, null, null))
        .extracting(Transaction::getName)
        .containsExactly("earn");
  }

  @Test
  void anUnknownCategoryIdIsRejected() {
    givenTransactions(transaction("spend", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)));

    assertThatThrownBy(() -> filter(null, null, 7, null, null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Invalid categoryId");
  }

  @Test
  void theStartDateIsInclusive() {
    givenTransactions(
        transaction("on", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 10)),
        transaction("before", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 9)));

    assertThat(filter(LocalDate.of(2026, 1, 10), null, null, null, null, null))
        .extracting(Transaction::getName)
        .containsExactly("on");
  }

  @Test
  void theEndDateIsInclusive() {
    givenTransactions(
        transaction("on", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 10)),
        transaction("after", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 11)));

    assertThat(filter(null, LocalDate.of(2026, 1, 10), null, null, null, null))
        .extracting(Transaction::getName)
        .containsExactly("on");
  }

  @Test
  void amountBoundsAreInclusive() {
    givenTransactions(
        transaction("low", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("mid", Category.EXPENSE, 20.0, LocalDate.of(2026, 1, 2)),
        transaction("high", Category.EXPENSE, 30.0, LocalDate.of(2026, 1, 3)));

    assertThat(filter(null, null, null, null, 10.0, 20.0))
        .extracting(Transaction::getName)
        .containsExactlyInAnyOrder("low", "mid");
  }

  @Test
  void tagFilterRequiresEveryRequestedTag() {
    givenTransactions(
        transaction("both", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1), "food", "work"),
        transaction("one", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 2), "food"));

    assertThat(filter(null, null, null, List.of("food", "work"), null, null))
        .extracting(Transaction::getName)
        .containsExactly("both");
  }

  @Test
  void anEmptyTagListMatchesEverything() {
    givenTransactions(
        transaction("untagged", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("tagged", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 2), "food"));

    assertThat(filter(null, null, null, List.of(), null, null)).hasSize(2);
  }

  @Test
  void criteriaCombine() {
    givenTransactions(
        transaction("match", Category.EXPENSE, 50.0, LocalDate.of(2026, 2, 15), "food"),
        transaction("wrongCategory", Category.INCOME, 50.0, LocalDate.of(2026, 2, 15), "food"),
        transaction("wrongDate", Category.EXPENSE, 50.0, LocalDate.of(2026, 5, 15), "food"),
        transaction("wrongAmount", Category.EXPENSE, 5.0, LocalDate.of(2026, 2, 15), "food"),
        transaction("wrongTag", Category.EXPENSE, 50.0, LocalDate.of(2026, 2, 15), "travel"));

    List<Transaction> result =
        filter(
            LocalDate.of(2026, 2, 1),
            LocalDate.of(2026, 2, 28),
            EXPENSE,
            List.of("food"),
            10.0,
            100.0);

    assertThat(result).extracting(Transaction::getName).containsExactly("match");
  }

  @Test
  void spendingSumsOnlyExpenses() {
    givenTransactions(
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("b", Category.EXPENSE, 15.5, LocalDate.of(2026, 1, 2)),
        transaction("c", Category.INCOME, 100.0, LocalDate.of(2026, 1, 3)));

    assertThat(
            service.getSpendingByAccountDuringByTagsBetweenAmount(
                account, null, null, null, null, null))
        .isEqualTo(25.5);
  }

  @Test
  void incomeSumsOnlyIncome() {
    givenTransactions(
        transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)),
        transaction("c", Category.INCOME, 100.0, LocalDate.of(2026, 1, 3)));

    assertThat(
            service.getIncomeByAccountDuringByTagsBetweenAmount(
                account, null, null, null, null, null))
        .isEqualTo(100.0);
  }

  @Test
  void balanceIsIncomeMinusSpending() {
    givenTransactions(
        transaction("a", Category.EXPENSE, 40.0, LocalDate.of(2026, 1, 1)),
        transaction("c", Category.INCOME, 100.0, LocalDate.of(2026, 1, 3)));

    assertThat(service.getBalanceOf(account)).isEqualTo(60.0);
  }

  @Test
  void anEmptyAccountHasAZeroBalance() {
    givenTransactions();

    assertThat(service.getBalanceOf(account)).isZero();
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

  @Test
  void filteringLoadsEveryTransactionForTheAccount() {
    givenTransactions(transaction("a", Category.EXPENSE, 10.0, LocalDate.of(2026, 1, 1)));

    filter(null, null, null, null, 1.0, 2.0);

    org.mockito.Mockito.verify(transactionRepository).findAllByAccount(account);
    org.mockito.Mockito.verifyNoMoreInteractions(transactionRepository);
  }
}
