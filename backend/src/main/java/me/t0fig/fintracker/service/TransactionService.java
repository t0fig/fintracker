package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TagRepository;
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
  private final AccountRepository accountRepository;
  private final TagRepository tagRepository;

  public TransactionService(
      TransactionRepository transactionRepository,
      AccountRepository accountRepository,
      TagRepository tagRepository) {
    this.transactionRepository = transactionRepository;
    this.accountRepository = accountRepository;
    this.tagRepository = tagRepository;
  }

  public Optional<Transaction> getByIdAndAccount(Long id, Account account) {
    return transactionRepository.findByIdAndAccount(id, account);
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
    Set<Tag> tags = transaction.getTags();
    transaction.setTags(new LinkedHashSet<>());
    transaction = transactionRepository.save(transaction);
    addTagsToTransaction(account, tags, transaction);
    account.addTransaction(transaction);
    accountRepository.save(account);
    return transaction.getId();
  }

  @Transactional
  public void updateByIdAndAccount(Long id, Account account, Transaction transaction) {
    transactionRepository
        .findByIdAndAccount(id, account)
        .ifPresentOrElse(
            (originalTransaction) -> {
              transaction.setId(id);
              Set<Tag> tags = transaction.getTags();
              transaction.removeTags(Set.copyOf(originalTransaction.getTags()));
              transaction.setTags(new LinkedHashSet<>());
              addTagsToTransaction(account, tags, transaction);
              accountRepository.save(account);
              transaction.setAccount(account);
              transactionRepository.save(transaction);
            },
            () -> {
              throw new NotFoundException(
                  String.format(
                      "Transaction with id %d was not found under current account with name %s!",
                      id, account.getName()));
            });
  }

  private void addTagsToTransaction(Account account, Set<Tag> tags, Transaction transaction) {
    for (Tag tag : tags) {
      Optional<Tag> t = tagRepository.findByNameAndAccount(tag.getName(), account);
      if (t.isPresent()) {
        tag = t.get();
      } else {
        tag = tagRepository.save(tag);
        account.addTag(tag);
      }
      transaction.addTag(tag);
    }
  }

  @Transactional
  public void deleteTransactionByIdAndAccount(Long id, Account account) {
    Transaction transaction =
        transactionRepository
            .findByIdAndAccount(id, account)
            .orElseThrow(
                () ->
                    new NotFoundException(String.format("Transaction with id %d not found!", id)));
    List<Tag> tags = List.copyOf(transaction.getTags());
    for (Tag tag : tags) {
      transaction.removeTag(tag);
    }
    transactionRepository.save(transaction);
    account.removeTransaction(transaction);
    accountRepository.save(account);
  }
}
