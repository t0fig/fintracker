package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import me.t0fig.fintracker.AbstractPostgresIT;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.RecurringTemplate;
import me.t0fig.fintracker.model.Repetition;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.TagUses;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class TagRenameIT extends AbstractPostgresIT {

  private static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired private UserRepository userRepository;
  @Autowired private AccountRepository accountRepository;
  @Autowired private TransactionService transactionService;
  @Autowired private TagService tagService;
  @Autowired private RepetitionService repetitionService;
  @Autowired private TransactionTemplate transactions;
  @Autowired private JdbcTemplate jdbc;

  private Long accountId;

  @BeforeEach
  void freshAccount() {
    String id = "tags-" + SEQ.incrementAndGet();
    accountId = userRepository.save(new User(id, "kc-" + id)).getAccounts().getFirst().getId();
  }

  private Account account() {
    return accountRepository.findById(accountId).orElseThrow();
  }

  private void add(String payee, String... tags) {
    Transaction transaction =
        Transaction.builder()
            .payee(payee)
            .type(TransactionType.EXPENSE)
            .amount(money(1))
            .date(LocalDate.of(2026, 11, 3))
            .build();
    for (String tag : tags) {
      transaction.getTags().add(new Tag(tag));
    }
    transactions.executeWithoutResult(status -> transactionService.add(account(), transaction));
  }

  private Long tagId(String name) {
    return tagService.getAllByAccount(account()).stream()
        .filter(tag -> tag.getName().equals(name))
        .findFirst()
        .orElseThrow()
        .getId();
  }

  private Map<String, TagUses> countsByName() {
    Map<Long, TagUses> counts = tagService.useCounts(account());
    return tagService.getAllByAccount(account()).stream()
        .collect(
            Collectors.toMap(Tag::getName, tag -> counts.getOrDefault(tag.getId(), TagUses.NONE)));
  }

  private static TagUses transactionsOnly(long count) {
    return new TagUses(count, 0);
  }

  private List<String> tagsOf(String payee) {
    return jdbc.queryForList(
        "select g.name from tags g join tag_transaction tt on tt.tag_id = g.id"
            + " join transactions t on t.id = tt.transaction_id"
            + " where t.account_id = ? and t.payee = ? order by g.name",
        String.class,
        accountId,
        payee);
  }

  @Test
  void countsIncludeUnusedTags() {
    add("a", "food", "work");
    add("b", "food");
    transactions.executeWithoutResult(status -> tagService.add("spare", account()));

    assertThat(countsByName())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "food", transactionsOnly(2),
                "work", transactionsOnly(1),
                "spare", transactionsOnly(0)));
  }

  @Test
  void renamingToAFreeNameKeepsItsTransactions() {
    add("a", "fod");

    tagService.rename(tagId("fod"), " food ", false, account());

    assertThat(tagsOf("a")).containsExactly("food");
  }

  @Test
  void renamingToATakenNameNeedsMergeAndThenMovesTheTransactions() {
    add("a", "food");
    add("b", "groceries");
    add("c", "food", "groceries");
    Long groceries = tagId("groceries");

    assertThatThrownBy(() -> tagService.rename(groceries, "food", false, account()))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Tag with name food already exists!");
    transactions.executeWithoutResult(
        status -> tagService.rename(groceries, "food", true, account()));

    assertThat(countsByName()).containsExactlyEntriesOf(Map.of("food", transactionsOnly(3)));
    assertThat(tagsOf("b")).containsExactly("food");
    assertThat(tagsOf("c")).containsExactly("food");
  }

  @Test
  void anotherAccountsTagCannotBeRenamed() {
    add("a", "food");
    Long theirs = tagId("food");
    freshAccount();

    assertThatThrownBy(() -> tagService.rename(theirs, "mine", false, account()))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void aDuplicateNameIsRejected() {
    Long id = tagService.add("food", account());

    assertThatThrownBy(() -> tagService.add("food", account()))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Tag with name food already exists!");
    assertThat(tagService.getByIdAndAccount(id, account()).getName()).isEqualTo("food");
  }

  @Test
  void deletingATagDetachesItAndKeepsItsTransactions() {
    add("a", "food", "work");

    tagService.deleteByIdAndAccount(tagId("food"), account());

    assertThat(tagsOf("a")).containsExactly("work");
    assertThat(countsByName()).containsExactlyEntriesOf(Map.of("work", transactionsOnly(1)));
  }

  @Test
  void aRecurringItemIsCountedApartFromTransactionsAndFollowsAMerge() {
    Repetition rent =
        new Repetition(
            LocalDate.now().plusYears(1),
            new RepetitionFrequencyMonths(1),
            new RepetitionEndNever());
    rent.setTemplate(
        RecurringTemplate.builder()
            .payee("Rent")
            .type(TransactionType.EXPENSE)
            .amount(money(800))
            .tags(new LinkedHashSet<>(List.of(new Tag("home"))))
            .build());
    Long id = transactions.execute(status -> repetitionService.add(account(), rent));
    add("a", "house");

    assertThat(countsByName())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of("home", new TagUses(0, 1), "house", new TagUses(1, 0)));
    transactions.executeWithoutResult(
        status -> tagService.rename(tagId("home"), "house", true, account()));

    assertThat(countsByName()).containsExactlyEntriesOf(Map.of("house", new TagUses(1, 1)));
    assertThat(repetitionService.getByIdAndAccount(id, account()).getTemplate().getTags())
        .extracting(Tag::getName)
        .containsExactly("house");
  }

  @Test
  void anotherAccountsTagCannotBeDeleted() {
    add("a", "food");
    Long theirs = tagId("food");
    freshAccount();

    assertThatThrownBy(() -> tagService.deleteByIdAndAccount(theirs, account()))
        .isInstanceOf(NotFoundException.class);
  }

  @Test
  void aTagAddedHereCanBeUsedByANewTransaction() {
    tagService.add("food", account());

    add("a", "food");

    assertThat(countsByName()).containsExactlyEntriesOf(Map.of("food", transactionsOnly(1)));
  }
}
