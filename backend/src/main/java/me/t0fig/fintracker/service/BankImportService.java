package me.t0fig.fintracker.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import me.t0fig.fintracker.repository.TransactionRepository;
import me.t0fig.fintracker.repository.TransactionSpecifications;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BankImportService {

  private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("id"));

  private final TransactionService transactionService;
  private final TransactionRepository transactionRepository;

  public BankImportService(
      TransactionService transactionService, TransactionRepository transactionRepository) {
    this.transactionService = transactionService;
    this.transactionRepository = transactionRepository;
  }

  public record Result(int imported, int duplicates, int zero, int categorised) {}

  public Result importRows(Account account, List<BankRow> rows) {
    List<BankRow> nonZero = rows.stream().filter(row -> !row.isZero()).toList();
    int zero = rows.size() - nonZero.size();
    if (nonZero.isEmpty()) {
      return new Result(0, 0, zero, 0);
    }
    Set<String> existing = existingKeys(account, nonZero);
    Map<String, Long> learned = learnedCategories(account, nonZero);
    List<Transaction> toAdd =
        nonZero.stream()
            .filter(row -> !existing.contains(key(row)))
            .map(row -> toTransaction(row, learned))
            .toList();
    transactionService.addAll(account, toAdd);
    int categorised = (int) toAdd.stream().filter(t -> t.getCategory() != null).count();
    return new Result(toAdd.size(), nonZero.size() - toAdd.size(), zero, categorised);
  }

  private Set<String> existingKeys(Account account, List<BankRow> rows) {
    LocalDate first = rows.stream().map(BankRow::date).min(Comparator.naturalOrder()).orElseThrow();
    LocalDate last = rows.stream().map(BankRow::date).max(Comparator.naturalOrder()).orElseThrow();
    TransactionFilter window =
        new TransactionFilter(first, last, null, List.of(), false, null, null, null, null);
    Set<String> keys = new HashSet<>();
    for (Transaction transaction : transactionService.list(account, window)) {
      keys.add(
          key(
              transaction.getDate(),
              transaction.getPayee(),
              transaction.getAmount().toPlainString(),
              transaction.getType()));
    }
    return keys;
  }

  private Map<String, Long> learnedCategories(Account account, List<BankRow> rows) {
    Set<String> payees = rows.stream().map(row -> normal(row.payee())).collect(Collectors.toSet());
    Map<String, Long> learned = new HashMap<>();
    for (Transaction earlier :
        transactionRepository.findAll(
            TransactionSpecifications.categorisedPayees(account, payees), NEWEST_FIRST)) {
      learned.putIfAbsent(
          normal(earlier.getPayee()) + "|" + earlier.getType(), earlier.getCategory().getId());
    }
    return learned;
  }

  private static Transaction toTransaction(BankRow row, Map<String, Long> learned) {
    Long categoryId = learned.get(normal(row.payee()) + "|" + row.type());
    return Transaction.builder()
        .date(row.date())
        .payee(row.payee())
        .memo(row.memo())
        .amount(row.amount())
        .type(row.type())
        .category(categoryId == null ? null : Category.reference(categoryId))
        .build();
  }

  private static String key(BankRow row) {
    return key(row.date(), row.payee(), row.amount().toPlainString(), row.type());
  }

  private static String key(LocalDate date, String payee, String amount, TransactionType type) {
    return date + "|" + normal(payee) + "|" + amount + "|" + type;
  }

  private static String normal(String text) {
    return text.strip().toLowerCase(Locale.ROOT);
  }
}
