package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.CategoryQueries;
import me.t0fig.fintracker.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Resolving a transaction's category; the category endpoints are covered by CategoryServiceIT.
@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

  @Mock private CategoryQueries categoryQueries;
  @Mock private CategoryRepository categoryRepository;

  private CategoryService service;
  private Account account;
  private Category groceries;

  @BeforeEach
  void setUp() {
    service = new CategoryService(categoryQueries, categoryRepository);
    account = new Account("main");
    groceries = category("Groceries", TransactionType.EXPENSE);
    groceries.setId(5L);
  }

  private static Category category(String name, TransactionType kind) {
    return new Category(name, "Food", CategoryKind.of(kind), CategoryColor.AMBER, "🛒", null);
  }

  private static Transaction transaction(TransactionType type, Long categoryId) {
    return Transaction.builder()
        .payee("shop")
        .type(type)
        .category(categoryId == null ? null : Category.reference(categoryId))
        .amount(new BigDecimal("1.00"))
        .date(LocalDate.of(2026, 1, 1))
        .build();
  }

  private void givenCategories(Category... categories) {
    when(categoryRepository.findAllByAccountOrderByPositionAscIdAsc(account))
        .thenReturn(List.of(categories));
  }

  private static Transaction named(TransactionType type, String category) {
    Transaction transaction = transaction(type, null);
    transaction.setCategory(Category.named(category));
    return transaction;
  }

  @Test
  void anImportedNameUsesTheExistingCategoryOrCreatesOneOnceWithTheRowsType() {
    givenCategories(groceries);
    when(categoryRepository.nextPosition(account)).thenReturn(14);
    when(categoryRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    Transaction rewe = named(TransactionType.EXPENSE, "Groceries");
    Transaction bonus = named(TransactionType.INCOME, "Bonus");
    Transaction secondBonus = named(TransactionType.INCOME, "Bonus");

    service.resolveAll(account, List.of(rewe, bonus, secondBonus));

    assertThat(rewe.getCategory()).isSameAs(groceries);
    assertThat(bonus.getCategory()).isSameAs(secondBonus.getCategory());
    assertThat(bonus.getCategory().getKind()).isEqualTo(CategoryKind.INCOME);
    assertThat(bonus.getCategory().getGroupName()).isEqualTo("Imported");
    assertThat(bonus.getCategory().getAccount()).isSameAs(account);
    assertThat(bonus.getCategory().getPosition()).isEqualTo(14);
    verify(categoryRepository, times(1)).save(any());
  }

  @Test
  void anImportedNameOfTheOtherKindIsRejected() {
    givenCategories(groceries);

    assertThatThrownBy(
            () -> service.resolveAll(account, List.of(named(TransactionType.INCOME, "Groceries"))))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category Groceries is for expense transactions!");
  }

  @Test
  void aTransactionGetsTheAccountsCategoryForTheRequestedId() {
    givenCategories(groceries);
    Transaction transaction = transaction(TransactionType.EXPENSE, 5L);

    service.resolve(account, transaction);

    assertThat(transaction.getCategory()).isSameAs(groceries);
  }

  @Test
  void anUncategorisedTransactionStaysUncategorised() {
    Transaction transaction = transaction(TransactionType.INCOME, null);

    service.resolve(account, transaction);

    assertThat(transaction.getCategory()).isNull();
  }

  @Test
  void aCategoryOfTheOtherKindIsRejected() {
    givenCategories(groceries);

    assertThatThrownBy(() -> service.resolve(account, transaction(TransactionType.INCOME, 5L)))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category Groceries is for expense transactions!");
  }

  @Test
  void aCategoryOutsideTheAccountIsABadRequest() {
    givenCategories(groceries);

    assertThatThrownBy(() -> service.resolve(account, transaction(TransactionType.EXPENSE, 6L)))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category with id 6 not found!");
  }

  @Test
  void aTransferCategoryFitsIncomeAndExpenseTransactions() {
    Category transfers =
        new Category("Transfers", "Other", CategoryKind.TRANSFER, CategoryColor.BLUE, "🔁", 14);
    transfers.setId(7L);
    givenCategories(transfers);
    Transaction in = transaction(TransactionType.INCOME, 7L);
    Transaction out = transaction(TransactionType.EXPENSE, 7L);

    service.resolveAll(account, List.of(in, out));

    assertThat(in.getCategory()).isSameAs(transfers);
    assertThat(out.getCategory()).isSameAs(transfers);
  }
}
