package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.TransactionSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransactionService {

  public static final int MAX_PAGE_SIZE = 500;
  public static final int MAX_MONTHS = 24;
  public static final int MAX_PAYEES = 200;
  private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("id"));

  private final TransactionRepository transactionRepository;
  private final TagService tagService;
  private final CategoryService categoryService;

  public TransactionService(
      TransactionRepository transactionRepository,
      TagService tagService,
      CategoryService categoryService) {
    this.transactionRepository = transactionRepository;
    this.tagService = tagService;
    this.categoryService = categoryService;
  }

  public Transaction getByIdAndAccount(Long id, Account account) {
    return transactionRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Transaction with id %d not found!", id)));
  }

  public List<Transaction> list(Account account, TransactionFilter filter) {
    return transactionRepository.findAll(
        TransactionSpecifications.filtered(account, filter), NEWEST_FIRST);
  }

  public Page<Transaction> page(Account account, TransactionFilter filter, int page, int size) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new InvalidInputException(
          String.format("Page must be 0 or more and size between 1 and %d!", MAX_PAGE_SIZE));
    }
    return transactionRepository.findAll(
        TransactionSpecifications.filtered(account, filter),
        PageRequest.of(page, size, NEWEST_FIRST));
  }

  public BigDecimal income(Account account, TransactionFilter filter) {
    return counted(account, filter.withType(TransactionType.INCOME));
  }

  public BigDecimal spending(Account account, TransactionFilter filter) {
    return counted(account, filter.withType(TransactionType.EXPENSE));
  }

  public BigDecimal balance(Account account) {
    return total(of(account, TransactionType.INCOME))
        .subtract(total(of(account, TransactionType.EXPENSE)));
  }

  private static Specification<Transaction> of(Account account, TransactionType type) {
    return TransactionSpecifications.filtered(account, TransactionFilter.NONE.withType(type));
  }

  private BigDecimal counted(Account account, TransactionFilter filter) {
    return total(
        TransactionSpecifications.filtered(account, filter)
            .and(TransactionSpecifications.countedInTotals()));
  }

  private BigDecimal total(Specification<Transaction> specification) {
    return transactionRepository.sumAmount(specification).setScale(2, RoundingMode.HALF_UP);
  }

  public List<CategoryTotal> spendingByCategory(Account account, TransactionFilter filter) {
    return transactionRepository
        .sumAmountByCategory(
            TransactionSpecifications.filtered(account, filter.withType(TransactionType.EXPENSE))
                .and(TransactionSpecifications.countedInTotals()))
        .stream()
        .map(t -> new CategoryTotal(t.categoryId(), t.amount().setScale(2, RoundingMode.HALF_UP)))
        .toList();
  }

  public List<MonthTotal> monthlyTotals(Account account, YearMonth last, int months) {
    if (months < 1 || months > MAX_MONTHS) {
      throw new InvalidInputException(
          String.format("Months must be between 1 and %d!", MAX_MONTHS));
    }
    List<MonthTotal> totals = new ArrayList<>();
    for (YearMonth month = last.minusMonths(months - 1L);
        !month.isAfter(last);
        month = month.plusMonths(1)) {
      TransactionFilter inMonth = TransactionFilter.between(month.atDay(1), month.atEndOfMonth());
      totals.add(new MonthTotal(month, income(account, inMonth), spending(account, inMonth)));
    }
    return totals;
  }

  @Transactional
  public Long add(Account account, Transaction transaction) {
    categoryService.resolve(account, transaction);
    transaction.setTags(tagService.resolve(account, transaction.getTags()));
    account.addTransaction(transaction);
    return transactionRepository.save(transaction).getId();
  }

  @Transactional
  public void addAll(Account account, List<Transaction> transactions) {
    categoryService.resolveAll(account, transactions);
    Map<String, Tag> tags =
        tagService
            .resolve(account, transactions.stream().flatMap(t -> t.getTags().stream()).toList())
            .stream()
            .collect(Collectors.toMap(Tag::getName, Function.identity()));
    for (Transaction transaction : transactions) {
      transaction.setTags(
          transaction.getTags().stream()
              .map(tag -> tags.get(tag.getName()))
              .filter(Objects::nonNull)
              .collect(Collectors.toCollection(LinkedHashSet::new)));
      account.addTransaction(transaction);
    }
    transactionRepository.saveAll(transactions);
  }

  @Transactional
  public void updateByIdAndAccount(Long id, Account account, Transaction changes) {
    Transaction transaction = getByIdAndAccount(id, account);
    categoryService.resolve(account, changes);
    transaction.applyFrom(changes);
    transaction.setCategory(changes.getCategory());
    transaction.setTags(tagService.resolve(account, changes.getTags()));
  }

  @Transactional
  public void deleteTransactionByIdAndAccount(Long id, Account account) {
    account.removeTransaction(getByIdAndAccount(id, account));
  }

  @Transactional
  public void categorise(Account account, List<Long> ids, Long categoryId) {
    Set<Long> wanted = new LinkedHashSet<>(ids);
    List<Transaction> found = transactionRepository.findAllByAccountAndIdIn(account, wanted);
    if (found.size() != wanted.size()) {
      Set<Long> present = found.stream().map(Transaction::getId).collect(Collectors.toSet());
      Long missing = wanted.stream().filter(id -> !present.contains(id)).findFirst().orElseThrow();
      throw new NotFoundException(String.format("Transaction with id %d not found!", missing));
    }
    categoryService.categoriseAll(account, found, categoryId);
  }

  public List<Payee> latestPayees(Account account) {
    return transactionRepository.findLatestPayees(account.getId(), MAX_PAYEES).stream()
        .map(p -> new Payee(p.getPayee(), TransactionType.valueOf(p.getType()), p.getCategoryId()))
        .toList();
  }
}
