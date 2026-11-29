package me.t0fig.fintracker.tenancy;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.model.User;
import me.t0fig.fintracker.model.repetition_end.RepetitionEndNever;
import me.t0fig.fintracker.model.repetition_frequency.RepetitionFrequencyMonths;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.CategoryRepository;
import me.t0fig.fintracker.repository.RepetitionRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.UserRepository;
import me.t0fig.fintracker.service.AccountService;
import me.t0fig.fintracker.service.CategoryService;
import me.t0fig.fintracker.service.RepetitionService;
import me.t0fig.fintracker.service.TagService;
import me.t0fig.fintracker.service.TransactionService;
import me.t0fig.fintracker.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CrossAccountIsolationIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionRepository transactionRepository;
  @Autowired private TagRepository tagRepository;
  @Autowired private RepetitionRepository repetitionRepository;
  @Autowired private CategoryRepository categoryRepository;
  @Autowired private CategoryService categoryService;
  @Autowired private AccountService accountService;
  @Autowired private TransactionService transactionService;
  @Autowired private TagService tagService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private UserService userService;

  private Tenant alice;
  private Tenant bob;

  private record Tenant(
      User user,
      Account account,
      Long transactionId,
      Long tagId,
      Long repetitionId,
      Long groceriesId) {}

  @BeforeEach
  void seedTwoTenants() {
    alice = seed("alice");
    bob = seed("bob");
  }

  private Transaction transaction(String name) {
    return Transaction.builder()
        .payee(name)
        .type(TransactionType.EXPENSE)
        .amount(money(10))
        .date(LocalDate.of(2026, 1, 1))
        .memo("")
        .build();
  }

  private Tenant seed(String who) {
    String suffix = who + "-" + SEQ.incrementAndGet();
    User user = userRepository.save(new User("user-" + suffix, "kc-" + suffix));
    Account account = user.getAccounts().getFirst();

    Long transactionId = transactionService.add(account, transaction("tx-" + suffix));
    Long tagId = tagService.add("tag-" + suffix, account);

    Repetition repetition =
        new Repetition(
            LocalDate.of(2026, 1, 1), new RepetitionFrequencyMonths(1), new RepetitionEndNever());
    repetition.setTransaction(transaction("rep-" + suffix));
    repetition.setAccount(account);
    Long repetitionId = repetitionRepository.save(repetition).getId();
    Long groceriesId =
        account.getCategories().stream()
            .filter(category -> category.getName().equals("Groceries"))
            .findFirst()
            .orElseThrow()
            .getId();

    return new Tenant(user, account, transactionId, tagId, repetitionId, groceriesId);
  }

  @Test
  void aTransactionIsUnreachableFromAnotherAccount() {
    assertThatThrownBy(
            () -> transactionService.getByIdAndAccount(bob.transactionId(), alice.account()))
        .isInstanceOf(NotFoundException.class);
    assertThat(transactionService.getByIdAndAccount(bob.transactionId(), bob.account()))
        .isNotNull();
  }

  @Test
  void listingReturnsOnlyTheOwnAccountsTransactions() {
    assertThat(transactionService.list(alice.account(), TransactionFilter.NONE))
        .extracting(Transaction::getId)
        .containsExactly(alice.transactionId())
        .doesNotContain(bob.transactionId());
  }

  @Test
  void updatingAnotherAccountsTransactionIsNotFoundAndChangesNothing() {
    assertThatThrownBy(() ->
            transactionService.updateByIdAndAccount(
                bob.transactionId(), alice.account(), transaction("hijacked")))
        .isInstanceOf(NotFoundException.class);

    assertThat(transactionRepository.findByIdAndAccount(bob.transactionId(), bob.account()))
        .get()
        .extracting(Transaction::getPayee)
        .asString()
        .startsWith("tx-bob");
  }

  @Test
  void deletingAnotherAccountsTransactionIsNotFoundAndLeavesItInPlace() {
    assertThatThrownBy(() ->
            transactionService.deleteTransactionByIdAndAccount(
                bob.transactionId(), alice.account()))
        .isInstanceOf(NotFoundException.class);

    assertThat(transactionRepository.findByIdAndAccount(bob.transactionId(), bob.account()))
        .isPresent();
  }

  @Test
  void tagListingIsScopedToTheAccount() {
    assertThat(tagService.getAllByAccount(alice.account()))
        .extracting(Tag::getId)
        .containsExactly(alice.tagId())
        .doesNotContain(bob.tagId());
  }

  @Test
  void deletingAnotherAccountsTagIsNotFoundAndLeavesItInPlace() {
    assertThatThrownBy(() -> tagService.deleteByIdAndAccount(bob.tagId(), alice.account()))
        .isInstanceOf(NotFoundException.class);

    assertThat(tagRepository.findByIdAndAccount(bob.tagId(), bob.account())).isPresent();
  }

  @Test
  void accountListingIsScopedToTheOwner() {
    assertThat(accountService.getAllByOwner(alice.user()))
        .extracting(Account::getId)
        .containsExactly(alice.account().getId())
        .doesNotContain(bob.account().getId());
  }

  @Test
  void renamingAnotherOwnersAccountIsNotFoundAndChangesNothing() {
    assertThatThrownBy(() ->
            accountService.updateByIdAndOwner(
                bob.account().getId(), "HIJACKED", null, alice.user()))
        .isInstanceOf(NotFoundException.class);

    assertThat(accountRepository.findByIdAndOwner(bob.account().getId(), bob.user()))
        .get()
        .extracting(Account::getName)
        .isEqualTo(User.FIRST_ACCOUNT_NAME);
  }

  @Test
  void deletingAnotherOwnersAccountIsNotFoundAndLeavesItInPlace() {
    assertThatThrownBy(() -> accountService.deleteByIdAndOwner(bob.account().getId(), alice.user()))
        .isInstanceOf(NotFoundException.class);

    assertThat(accountRepository.findByIdAndOwner(bob.account().getId(), bob.user())).isPresent();
  }

  @Test
  void repetitionListingIsScopedToTheAccount() {
    assertThat(repetitionService.getRepetitions(alice.account()))
        .extracting(Repetition::getId)
        .containsExactly(alice.repetitionId())
        .doesNotContain(bob.repetitionId());
  }

  @Test
  void deletingAnotherAccountsRepetitionIsNotFound() {
    assertThatThrownBy(
            () -> repetitionService.deleteByIdAndAccount(bob.repetitionId(), alice.account()))
        .isInstanceOf(NotFoundException.class);

    assertThat(repetitionRepository.findByIdAndAccount(bob.repetitionId(), bob.account()))
        .isPresent();
  }

  @Test
  void switchingToAnotherOwnersAccountIsNotFoundAndKeepsTheCurrentOne() {
    assertThatThrownBy(
            () -> userService.setCurrentAccountOfUser(bob.account().getId(), alice.user()))
        .isInstanceOf(NotFoundException.class);

    assertThat(userRepository.findById(alice.user().getId()))
        .get()
        .extracting(user -> user.getCurrentAccount().getId())
        .isEqualTo(alice.account().getId());
  }

  @Test
  void anotherOwnersAccountTagOrRepetitionIsUnreachableById() {
    assertThatThrownBy(() -> accountService.getByIdAndOwner(bob.account().getId(), alice.user()))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(() -> tagService.getByIdAndAccount(bob.tagId(), alice.account()))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(
            () -> repetitionService.getByIdAndAccount(bob.repetitionId(), alice.account()))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void updatingAnotherAccountsRepetitionIsNotFoundAndChangesNothing() {
    Repetition changes =
        new Repetition(
            LocalDate.of(2026, 2, 1), new RepetitionFrequencyMonths(2), new RepetitionEndNever());
    changes.setTransaction(transaction("hijacked"));

    assertThatThrownBy(() ->
            repetitionService.updateByIdAndAccount(bob.repetitionId(), alice.account(), changes))
        .isInstanceOf(NotFoundException.class);

    assertThat(repetitionRepository.findByIdAndAccount(bob.repetitionId(), bob.account()))
        .get()
        .extracting(Repetition::getStartDate)
        .isEqualTo(LocalDate.of(2026, 1, 1));
  }

  @Test
  void categoryListingIsScopedToTheAccount() {
    assertThat(categoryService.getAllByAccount(alice.account()))
        .hasSize(Category.defaults().size())
        .extracting(Category::getId)
        .doesNotContain(bob.groceriesId());
  }

  @Test
  void anotherAccountsCategoryIsUnreachableById() {
    Category changes = Category.defaults().getFirst();

    assertThatThrownBy(() -> categoryService.getByIdAndAccount(bob.groceriesId(), alice.account()))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(
            () -> categoryService.updateByIdAndAccount(bob.groceriesId(), alice.account(), changes))
        .isInstanceOf(NotFoundException.class);
    assertThatThrownBy(
            () -> categoryService.deleteByIdAndAccount(bob.groceriesId(), alice.account()))
        .isInstanceOf(NotFoundException.class);

    assertThat(categoryRepository.findByIdAndAccount(bob.groceriesId(), bob.account()))
        .get()
        .extracting(Category::getName)
        .isEqualTo("Groceries");
  }

  @Test
  void anotherAccountsCategoryCannotBeAssigned() {
    Transaction borrowed = transaction("borrowed");
    borrowed.setCategory(Category.reference(bob.groceriesId()));
    Repetition repetition =
        new Repetition(
            LocalDate.of(2026, 1, 1), new RepetitionFrequencyMonths(1), new RepetitionEndNever());
    Transaction template = transaction("borrowed-template");
    template.setCategory(Category.reference(bob.groceriesId()));
    repetition.setTransaction(template);
    Transaction update = transaction("borrowed-update");
    update.setCategory(Category.reference(bob.groceriesId()));

    assertThatThrownBy(() -> transactionService.add(alice.account(), borrowed))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Category with id %d not found!", bob.groceriesId());
    assertThatThrownBy(() -> repetitionService.add(alice.account(), repetition))
        .isInstanceOf(InvalidInputException.class);
    assertThatThrownBy(() ->
            transactionService.updateByIdAndAccount(alice.transactionId(), alice.account(), update))
        .isInstanceOf(InvalidInputException.class);

    assertThat(transactionService.list(alice.account(), TransactionFilter.NONE))
        .singleElement()
        .satisfies(stored -> assertThat(stored.getCategory()).isNull());
  }

  @Test
  void totalsOnlyCountTheOwnAccount() {
    assertThat(transactionService.spending(alice.account(), TransactionFilter.NONE))
        .isEqualTo(money(10));
    assertThat(transactionService.balance(alice.account())).isEqualTo(money(-10));
  }
}
