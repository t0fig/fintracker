package me.t0fig.fintracker.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;

class TransactionFilterPropertyTest {

  private static final LocalDate YEAR_START = LocalDate.of(2026, 1, 1);
  private static final List<String> VOCABULARY = List.of("food", "work", "travel");

  record Criteria(
      LocalDate start,
      LocalDate end,
      Integer category,
      List<String> tags,
      BigDecimal min,
      BigDecimal max) {

    Criteria refinedBy(Criteria extra) {
      return new Criteria(
          start != null ? start : extra.start,
          end != null ? end : extra.end,
          category != null ? category : extra.category,
          tags != null ? tags : extra.tags,
          min != null ? min : extra.min,
          max != null ? max : extra.max);
    }
  }

  private static Arbitrary<LocalDate> dayOfYear() {
    return Arbitraries.integers().between(0, 364).map(YEAR_START::plusDays);
  }

  private static Arbitrary<List<String>> tagSubset() {
    return Arbitraries.of(VOCABULARY).list().uniqueElements().ofMaxSize(3);
  }

  private static Arbitrary<BigDecimal> amounts(String min) {
    return Arbitraries.bigDecimals().between(new BigDecimal(min), new BigDecimal("100")).ofScale(2);
  }

  @Provide
  Arbitrary<List<Transaction>> ledgers() {
    Arbitrary<Transaction> transaction =
        Combinators.combine(
                Arbitraries.of(Category.class), amounts("0.01"), dayOfYear(), tagSubset())
            .as(
                (category, amount, date, tags) ->
                    Transaction.builder()
                        .name("t")
                        .category(category)
                        .amount(amount)
                        .date(date)
                        .tags(
                            tags.stream()
                                .map(Tag::new)
                                .collect(Collectors.toCollection(LinkedHashSet::new)))
                        .build());
    return transaction.list().ofMaxSize(25);
  }

  @Provide
  Arbitrary<Criteria> criteria() {
    return Combinators.combine(
            dayOfYear().injectNull(0.5),
            dayOfYear().injectNull(0.5),
            Arbitraries.of(0, 1).injectNull(0.5),
            tagSubset().injectNull(0.5),
            amounts("0").injectNull(0.5),
            amounts("0").injectNull(0.5))
        .as(Criteria::new);
  }

  private static List<Transaction> filter(List<Transaction> ledger, Criteria c) {
    TransactionRepository repository = mock(TransactionRepository.class);
    Account account = new Account("main");
    when(repository.findAllByAccount(account)).thenReturn(ledger);
    TransactionService service =
        new TransactionService(
            repository, mock(AccountRepository.class), mock(TagRepository.class));
    return service.getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
        account, c.start(), c.end(), c.category(), c.tags(), c.min(), c.max());
  }

  @Property
  void theResultIsASubsetSortedNewestFirst(
      @ForAll("ledgers") List<Transaction> ledger, @ForAll("criteria") Criteria criteria) {
    List<Transaction> result = filter(ledger, criteria);

    assertThat(ledger).containsAll(result);
    assertThat(result).hasSizeLessThanOrEqualTo(ledger.size());
    for (int i = 1; i < result.size(); i++) {
      assertThat(result.get(i).getDate()).isBeforeOrEqualTo(result.get(i - 1).getDate());
    }
  }

  @Property
  void addingACriterionNeverAddsResults(
      @ForAll("ledgers") List<Transaction> ledger,
      @ForAll("criteria") Criteria loose,
      @ForAll("criteria") Criteria extra) {
    List<Transaction> broad = filter(ledger, loose);
    List<Transaction> narrow = filter(ledger, loose.refinedBy(extra));

    assertThat(broad).containsAll(narrow);
  }

  @Property
  void incomeAndExpensePartitionTheUnfilteredSet(@ForAll("ledgers") List<Transaction> ledger) {
    Criteria none = new Criteria(null, null, null, null, null, null);
    List<Transaction> income =
        filter(ledger, new Criteria(null, null, Category.INCOME.getCategoryId(), null, null, null));
    List<Transaction> expense =
        filter(
            ledger, new Criteria(null, null, Category.EXPENSE.getCategoryId(), null, null, null));

    List<Transaction> union = new ArrayList<>(income);
    union.addAll(expense);
    assertThat(union).containsExactlyInAnyOrderElementsOf(filter(ledger, none));
    assertThat(income).noneMatch(expense::contains);
    assertThat(income).allMatch(t -> t.getCategory() == Category.INCOME);
    assertThat(expense).allMatch(t -> t.getCategory() == Category.EXPENSE);
  }

  // Deferred until money stopped being Double: with floating point, sums of
  // cents drift and this fails for reasons unrelated to the logic.
  @Property
  void theTotalsAddUpToTheCentForAnyLedger(@ForAll("ledgers") List<Transaction> ledger) {
    TransactionRepository repository = mock(TransactionRepository.class);
    Account account = new Account("main");
    when(repository.findAllByAccount(account)).thenReturn(ledger);
    TransactionService service =
        new TransactionService(
            repository, mock(AccountRepository.class), mock(TagRepository.class));

    BigDecimal income =
        service.getIncomeByAccountDuringByTagsBetweenAmount(account, null, null, null, null, null);
    BigDecimal spending =
        service.getSpendingByAccountDuringByTagsBetweenAmount(
            account, null, null, null, null, null);
    BigDecimal everything =
        ledger.stream().map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

    assertThat(income.add(spending)).isEqualByComparingTo(everything);
    assertThat(service.getBalanceOf(account)).isEqualByComparingTo(income.subtract(spending));
  }
}
