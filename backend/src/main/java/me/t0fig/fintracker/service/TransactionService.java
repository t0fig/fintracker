package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.TransactionSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransactionService {

  public static final int MAX_PAGE_SIZE = 500;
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
    return total(account, filter.withType(TransactionType.INCOME));
  }

  public BigDecimal spending(Account account, TransactionFilter filter) {
    return total(account, filter.withType(TransactionType.EXPENSE));
  }

  public BigDecimal balance(Account account) {
    return income(account, TransactionFilter.NONE)
        .subtract(spending(account, TransactionFilter.NONE));
  }

  private BigDecimal total(Account account, TransactionFilter filter) {
    return transactionRepository
        .sumAmount(TransactionSpecifications.filtered(account, filter))
        .setScale(2, RoundingMode.HALF_UP);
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
}
