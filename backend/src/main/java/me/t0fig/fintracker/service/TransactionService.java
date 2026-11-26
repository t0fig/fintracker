package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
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
  private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("id"));

  private final TransactionRepository transactionRepository;
  private final TagService tagService;

  public TransactionService(TransactionRepository transactionRepository, TagService tagService) {
    this.transactionRepository = transactionRepository;
    this.tagService = tagService;
  }

  public Transaction getByIdAndAccount(Long id, Account account) {
    return transactionRepository
        .findByIdAndAccount(id, account)
        .orElseThrow(
            () -> new NotFoundException(String.format("Transaction with id %d not found!", id)));
  }

  public List<Transaction> getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return transactionRepository.findAll(
        filtered(account, startDate, endDate, category, tags, minAmount, maxAmount), NEWEST_FIRST);
  }

  public Page<Transaction> getPage(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      int page,
      int size) {
    if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
      throw new IllegalArgumentException(
          String.format("Page must be 0 or more and size between 1 and %d!", MAX_PAGE_SIZE));
    }
    return transactionRepository.findAll(
        filtered(account, startDate, endDate, category, tags, minAmount, maxAmount),
        PageRequest.of(page, size, NEWEST_FIRST));
  }

  private static Specification<Transaction> filtered(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return TransactionSpecifications.filtered(
        account,
        startDate,
        endDate,
        category == null ? null : Category.fromId(category),
        tags,
        minAmount,
        maxAmount);
  }

  public BigDecimal getSpendingByAccountDuringByTagsBetweenAmount(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return total(account, Category.EXPENSE, startDate, endDate, tags, minAmount, maxAmount);
  }

  public BigDecimal getIncomeByAccountDuringByTagsBetweenAmount(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return total(account, Category.INCOME, startDate, endDate, tags, minAmount, maxAmount);
  }

  public BigDecimal getBalanceOf(Account account) {
    return total(account, Category.INCOME, null, null, null, null, null)
        .subtract(total(account, Category.EXPENSE, null, null, null, null, null));
  }

  private BigDecimal total(
      Account account,
      Category category,
      LocalDate startDate,
      LocalDate endDate,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    if (startDate == null
        && endDate == null
        && tags == null
        && minAmount == null
        && maxAmount == null) {
      return transactionRepository
          .sumByAccountAndCategory(account, category)
          .setScale(2, RoundingMode.HALF_UP);
    }
    return sum(
        transactionRepository.findAll(
            TransactionSpecifications.filtered(
                account, startDate, endDate, category, tags, minAmount, maxAmount)));
  }

  private static BigDecimal sum(List<Transaction> transactions) {
    return transactions.stream()
        .map(Transaction::getAmount)
        .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
  }

  @Transactional
  public Long add(Account account, Transaction transaction) {
    transaction.setTags(tagService.resolve(account, transaction.getTags()));
    account.addTransaction(transaction);
    return transactionRepository.save(transaction).getId();
  }

  @Transactional
  public void updateByIdAndAccount(Long id, Account account, Transaction changes) {
    Transaction transaction = getByIdAndAccount(id, account);
    transaction.applyFrom(changes);
    transaction.setTags(tagService.resolve(account, changes.getTags()));
  }

  @Transactional
  public void deleteTransactionByIdAndAccount(Long id, Account account) {
    account.removeTransaction(getByIdAndAccount(id, account));
  }
}
