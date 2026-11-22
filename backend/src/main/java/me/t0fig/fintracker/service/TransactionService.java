package me.t0fig.fintracker.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.NotFoundException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.repository.AccountRepository;
import me.t0fig.fintracker.repository.TagRepository;
import me.t0fig.fintracker.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TransactionService {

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

    return transactionRepository.findAllByAccount(account).stream()
        .filter(t -> category == null || t.getCategory() == Category.fromId(category))
        .filter(
            t ->
                tags == null
                    || t.getTags().stream()
                        .map(Tag::getName)
                        .collect(Collectors.toSet())
                        .containsAll(tags))
        .filter(
            t ->
                startDate == null
                    || t.getDate().isEqual(startDate)
                    || t.getDate().isAfter(startDate))
        .filter(
            t -> endDate == null || t.getDate().isEqual(endDate) || t.getDate().isBefore(endDate))
        .filter(t -> minAmount == null || t.getAmount().compareTo(minAmount) >= 0)
        .filter(t -> maxAmount == null || t.getAmount().compareTo(maxAmount) <= 0)
        .sorted((t1, t2) -> t2.getDate().compareTo(t1.getDate()))
        .toList();
  }

  public BigDecimal getSpendingByAccountDuringByTagsBetweenAmount(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return sum(
        getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            account,
            startDate,
            endDate,
            Category.EXPENSE.getCategoryId(),
            tags,
            minAmount,
            maxAmount));
  }

  public BigDecimal getIncomeByAccountDuringByTagsBetweenAmount(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount) {
    return sum(
        getTransactionsByAccountBetweenDateByCategoryByTagsBetweenAmount(
            account,
            startDate,
            endDate,
            Category.INCOME.getCategoryId(),
            tags,
            minAmount,
            maxAmount));
  }

  public BigDecimal getBalanceOf(Account account) {
    return getIncomeByAccountDuringByTagsBetweenAmount(account, null, null, null, null, null)
        .subtract(
            getSpendingByAccountDuringByTagsBetweenAmount(account, null, null, null, null, null));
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
