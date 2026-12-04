package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryColor;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition.end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition.frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class CategoryServiceIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private CategoryService categoryService;
  @Autowired private TransactionService transactionService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private TransactionTemplate transactions;

  private Long accountId;

  @BeforeEach
  void freshAccount() {
    String id = "categories-" + SEQ.incrementAndGet();
    accountId = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst().getId();
  }

  private Account account() {
    return accountRepository.findById(accountId).orElseThrow();
  }

  private static Category pets(Integer position) {
    return new Category("Pets", "Other", CategoryKind.EXPENSE, CategoryColor.TEAL, "🐾", position);
  }

  private Category named(String name) {
    return categoryService.getAllByAccount(account()).stream()
        .filter(category -> category.getName().equals(name))
        .findFirst()
        .orElseThrow();
  }

  private Long addTransaction(String categoryName) {
    Long categoryId = named(categoryName).getId();
    return transactions.execute(status ->
        transactionService.add(
            account(),
            Transaction.builder()
                .payee("shop")
                .type(TransactionType.EXPENSE)
                .category(Category.reference(categoryId))
                .amount(money(3))
                .date(LocalDate.of(2026, 11, 3))
                .build()));
  }

  @Test
  void aNewCategoryIsAppendedAfterTheLastOne() {
    int last =
        categoryService.getAllByAccount(account()).stream()
            .mapToInt(Category::getPosition)
            .max()
            .orElseThrow();

    Long id = categoryService.add(account(), pets(null));

    Category added = categoryService.getByIdAndAccount(id, account());
    assertThat(added.getPosition()).isEqualTo(last + 1);
    assertThat(added.getColor()).isEqualTo(CategoryColor.TEAL);
    assertThat(categoryService.getAllByAccount(account()).getLast().getName()).isEqualTo("Pets");
  }

  @Test
  void aMonthlyLimitIsStoredAndCanBeCleared() {
    Category limited = pets(null);
    limited.setMonthlyLimit(money(400));
    Long id = categoryService.add(account(), limited);

    assertThat(categoryService.getByIdAndAccount(id, account()).getMonthlyLimit())
        .isEqualTo(money(400));

    transactions.executeWithoutResult(
        status -> categoryService.updateByIdAndAccount(id, account(), pets(null)));

    assertThat(categoryService.getByIdAndAccount(id, account()).getMonthlyLimit()).isNull();
  }

  @Test
  void aDuplicateNameIsRejected() {
    assertThatThrownBy(() ->
            categoryService.add(
                account(),
                new Category(
                    "Groceries", "Food", CategoryKind.EXPENSE, CategoryColor.AMBER, "🛒", null)))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category with name Groceries already exists!");
  }

  @Test
  void aCategoryWithTransactionsKeepsItsKind() {
    addTransaction("Groceries");
    Category changes = named("Groceries");
    changes.setKind(CategoryKind.INCOME);

    assertThatThrownBy(
            () -> categoryService.updateByIdAndAccount(changes.getId(), account(), changes))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category Groceries has transactions, so its kind cannot change!");
    assertThat(named("Groceries").getKind()).isEqualTo(CategoryKind.EXPENSE);
  }

  @Test
  void aCategoryUsedByARecurringItemKeepsItsKind() {
    Long rentId = named("Rent").getId();
    Repetition rent =
        new Repetition(
            LocalDate.now().plusYears(1),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    rent.setTemplate(
        RecurringTemplate.builder()
            .payee("Landlord")
            .type(TransactionType.EXPENSE)
            .category(Category.reference(rentId))
            .amount(money(800))
            .build());
    transactions.executeWithoutResult(status -> repetitionService.add(account(), rent));
    Category changes = named("Rent");
    changes.setKind(CategoryKind.INCOME);

    assertThatThrownBy(() -> categoryService.updateByIdAndAccount(rentId, account(), changes))
        .isInstanceOf(InvalidInputException.class);
    assertThat(named("Rent").getKind()).isEqualTo(CategoryKind.EXPENSE);
  }

  @Test
  void anUnusedCategoryCanChangeKindAndKeepsItsPositionWhenNoneIsGiven() {
    Category fees = named("Fees");
    Category changes =
        new Category("Refunds", "Income", CategoryKind.INCOME, CategoryColor.LIME, "💰", null);

    categoryService.updateByIdAndAccount(fees.getId(), account(), changes);

    Category updated = categoryService.getByIdAndAccount(fees.getId(), account());
    assertThat(updated.getName()).isEqualTo("Refunds");
    assertThat(updated.getKind()).isEqualTo(CategoryKind.INCOME);
    assertThat(updated.getPosition()).isEqualTo(fees.getPosition());
  }

  @Test
  void deletingACategoryLeavesItsTransactionsUncategorised() {
    Long transaction = addTransaction("Groceries");

    categoryService.deleteByIdAndAccount(named("Groceries").getId(), account());

    assertThat(transactionService.getByIdAndAccount(transaction, account()).getCategory()).isNull();
  }

  @Test
  void aReorderSetsEveryPositionInOneCall() {
    List<Long> ids =
        new ArrayList<>(
            categoryService.getAllByAccount(account()).stream().map(Category::getId).toList());
    Collections.reverse(ids);

    categoryService.reorder(account(), ids);

    assertThat(categoryService.getAllByAccount(account()))
        .extracting(Category::getId)
        .containsExactlyElementsOf(ids);
  }

  @Test
  void aReorderMustListEveryOwnCategoryOnce() {
    List<Long> ids =
        categoryService.getAllByAccount(account()).stream().map(Category::getId).toList();
    Long theirs = named("Rent").getId();
    freshAccount();
    List<Long> mine =
        new ArrayList<>(
            categoryService.getAllByAccount(account()).stream().map(Category::getId).toList());

    assertThatThrownBy(() -> categoryService.reorder(account(), mine.subList(1, mine.size())))
        .isInstanceOf(InvalidInputException.class);
    mine.set(0, theirs);
    assertThatThrownBy(() -> categoryService.reorder(account(), mine))
        .isInstanceOf(InvalidInputException.class);
    assertThat(ids)
        .doesNotContainAnyElementsOf(
            categoryService.getAllByAccount(account()).stream().map(Category::getId).toList());
  }

  @Test
  void anotherAccountsCategoryCannotBeChangedOrDeleted() {
    Category theirs = named("Rent");
    freshAccount();

    assertThatThrownBy(
            () -> categoryService.updateByIdAndAccount(theirs.getId(), account(), theirs))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(() -> categoryService.deleteByIdAndAccount(theirs.getId(), account()))
        .isInstanceOf(NotFoundException.class);
  }
}
