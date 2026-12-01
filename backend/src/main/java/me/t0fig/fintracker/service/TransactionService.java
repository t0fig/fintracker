package me.t0fig.fintracker.service;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.CategoryTotal;
import me.t0fig.fintracker.model.MonthTotal;
import me.t0fig.fintracker.model.Payee;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionQueries;
import me.t0fig.fintracker.repository.TransactionWriter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransactionService {

  public static final int MAX_PAGE_SIZE = 500;
  public static final int MAX_MONTHS = 24;
  public static final int MAX_PAYEES = 200;

  private final TransactionQueries transactionQueries;
  private final TransactionWriter transactionWriter;
  private final TagService tagService;
  private final CategoryService categoryService;
  private final Validator validator;

  public TransactionService(
      TransactionQueries transactionQueries,
      TransactionWriter transactionWriter,
      TagService tagService,
      CategoryService categoryService,
      Validator validator) {
    this.transactionQueries = transactionQueries;
    this.transactionWriter = transactionWriter;
    this.tagService = tagService;
    this.categoryService = categoryService;
    this.validator = validator;
  }

  public Transaction getByIdAndAccount(Long id, Account account) {
    return transactionQueries
        .byId(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Transaction with id %d not found!", id)));
  }

  public List<Transaction> list(Account account, TransactionFilter filter) {
    return transactionQueries.list(account, filter);
  }

  public Page<Transaction> page(Account account, TransactionFilter filter, int page, int size) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new InvalidInputException(
          String.format("Page must be 0 or more and size between 1 and %d!", MAX_PAGE_SIZE));
    }
    TransactionQueries.Slice slice = transactionQueries.page(account, filter, page, size);
    return new PageImpl<>(slice.transactions(), PageRequest.of(page, size), slice.total());
  }

  public BigDecimal income(Account account, TransactionFilter filter) {
    return transactionQueries.countedTotal(account, filter.withType(TransactionType.INCOME));
  }

  public BigDecimal spending(Account account, TransactionFilter filter) {
    return transactionQueries.countedTotal(account, filter.withType(TransactionType.EXPENSE));
  }

  public BigDecimal balance(Account account) {
    return transactionQueries.balance(account);
  }

  public List<CategoryTotal> spendingByCategory(Account account, TransactionFilter filter) {
    return transactionQueries.spendingByCategory(account, filter);
  }

  public List<MonthTotal> monthlyTotals(Account account, YearMonth last, int months) {
    if (months < 1 || months > MAX_MONTHS) {
      throw new InvalidInputException(
          String.format("Months must be between 1 and %d!", MAX_MONTHS));
    }
    return transactionQueries.monthlyTotals(account, last, months);
  }

  @Transactional
  public Long add(Account account, Transaction transaction) {
    validate(List.of(transaction));
    categoryService.resolve(account, transaction);
    return transactionWriter.insert(
        account.getId(), transaction, tagService.resolve(account.getId(), transaction.getTags()));
  }

  @Transactional
  public void addAll(Account account, List<Transaction> transactions) {
    validate(transactions);
    categoryService.resolveAll(account, transactions);
    Map<String, Long> tagIds =
        tagService.resolve(
            account.getId(), transactions.stream().flatMap(t -> t.getTags().stream()).toList());
    transactionWriter.insertAll(account.getId(), transactions, tagIds);
  }

  @Transactional
  public void updateByIdAndAccount(Long id, Account account, Transaction changes) {
    getByIdAndAccount(id, account);
    validate(List.of(changes));
    categoryService.resolve(account, changes);
    transactionWriter.update(id, changes, tagService.resolve(account.getId(), changes.getTags()));
  }

  @Transactional
  public void deleteTransactionByIdAndAccount(Long id, Account account) {
    transactionWriter.delete(List.of(getByIdAndAccount(id, account).getId()));
  }

  @Transactional
  public void categorise(Account account, List<Long> ids, Long categoryId) {
    Set<Long> wanted = new LinkedHashSet<>(ids);
    List<Transaction> found = transactionQueries.byIds(account, wanted);
    if (found.size() != wanted.size()) {
      Set<Long> present = found.stream().map(Transaction::getId).collect(Collectors.toSet());
      Long missing = wanted.stream().filter(id -> !present.contains(id)).findFirst().orElseThrow();
      throw new NotFoundException(String.format("Transaction with id %d not found!", missing));
    }
    categoryService.categoriseAll(account, found, categoryId);
    transactionWriter.categorise(wanted, categoryId);
  }

  private void validate(List<Transaction> transactions) {
    Set<ConstraintViolation<?>> violations = new LinkedHashSet<>();
    for (Transaction transaction : transactions) {
      violations.addAll(validator.validate(transaction));
      transaction.getTags().forEach(tag -> violations.addAll(validator.validate(tag)));
    }
    if (!violations.isEmpty()) {
      throw new ConstraintViolationException(violations);
    }
  }

  public List<Payee> latestPayees(Account account) {
    return transactionQueries.latestPayees(account, MAX_PAYEES);
  }
}
