package me.t0fig.fintracker.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.BankImportSetup;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.PlannedRow;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.repository.AccountLocks;
import me.t0fig.fintracker.repository.BankImportSetupQueries;
import me.t0fig.fintracker.repository.TransactionQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class BankImportService {

  private final TransactionService transactionService;
  private final TransactionQueries transactionQueries;
  private final AccountLocks accountLocks;
  private final BankImportSetupQueries setups;

  public BankImportService(
      TransactionService transactionService,
      TransactionQueries transactionQueries,
      AccountLocks accountLocks,
      BankImportSetupQueries setups) {
    this.transactionService = transactionService;
    this.transactionQueries = transactionQueries;
    this.accountLocks = accountLocks;
    this.setups = setups;
  }

  public record Result(int imported, int duplicates, int zero, int categorised) {

    public static Result of(List<PlannedRow> planned) {
      return new Result(
          count(planned, PlannedRow.Status.NEW),
          count(planned, PlannedRow.Status.DUPLICATE),
          count(planned, PlannedRow.Status.ZERO),
          (int)
              planned.stream()
                  .filter(p -> p.status() == PlannedRow.Status.NEW && p.categoryId() != null)
                  .count());
    }

    private static int count(List<PlannedRow> planned, PlannedRow.Status status) {
      return (int) planned.stream().filter(p -> p.status() == status).count();
    }
  }

  public record Preview(
      List<BankStatementParser.Line> lines,
      BankStatementParser.Table table,
      BankMapping guess,
      boolean saved) {}

  @Transactional(readOnly = true)
  public Preview preview(
      Account account, String content, Character separator, Integer headerRow, boolean useSaved) {
    char chosen = separator == null ? BankStatementParser.detectSeparator(content) : separator;
    List<BankStatementParser.Line> lines = BankStatementParser.lines(content, chosen);
    Map<String, Integer> layouts = layouts(lines, chosen, headerRow);
    Optional<BankImportSetup> saved =
        useSaved ? savedSetup(account, layouts.keySet()) : Optional.empty();
    BankStatementParser.Table table =
        BankStatementParser.table(
            lines, saved.map(setup -> layouts.get(setup.layout())).orElse(headerRow));
    BankMapping guess =
        saved
            .map(setup -> setup.mapping().withHeaderRow(table.headerRow()))
            .orElseGet(() -> BankStatementParser.guess(table, chosen));
    return new Preview(lines, table, guess, saved.isPresent());
  }

  private static Map<String, Integer> layouts(
      List<BankStatementParser.Line> lines, char separator, Integer headerRow) {
    Map<String, Integer> layouts = new LinkedHashMap<>();
    for (BankStatementParser.Line line :
        lines.subList(0, Math.min(BankStatementParser.HEADER_CANDIDATES, lines.size()))) {
      if (headerRow == null || line.number() == headerRow) {
        layouts.putIfAbsent(BankStatementParser.layout(separator, line.cells()), line.number());
      }
    }
    return layouts;
  }

  @Transactional(readOnly = true)
  public Optional<BankImportSetup> savedSetup(Account account, Collection<String> layouts) {
    return layouts.isEmpty() ? Optional.empty() : setups.newest(account, layouts);
  }

  public Result importStatement(Account account, BankStatement statement) {
    Result result = importRows(account, statement.rows());
    setups.save(account, statement.layout(), statement.mapping());
    return result;
  }

  @Transactional(readOnly = true)
  public List<PlannedRow> plan(Account account, List<BankRow> rows) {
    List<BankRow> nonZero = rows.stream().filter(row -> !row.isZero()).toList();
    Set<String> existing = nonZero.isEmpty() ? Set.of() : existingKeys(account, nonZero);
    Map<String, Long> learned = nonZero.isEmpty() ? Map.of() : learnedCategories(account, nonZero);
    return rows.stream()
        .map(row -> {
          if (row.isZero()) {
            return new PlannedRow(row, PlannedRow.Status.ZERO, null);
          }
          PlannedRow.Status status =
              existing.contains(key(row)) ? PlannedRow.Status.DUPLICATE : PlannedRow.Status.NEW;
          return new PlannedRow(row, status, learned.get(normal(row.payee()) + "|" + row.type()));
        })
        .toList();
  }

  public Result importRows(Account account, List<BankRow> rows) {
    accountLocks.lockUntilCommit(account.getId());
    List<PlannedRow> planned = plan(account, rows);
    transactionService.addAll(
        account,
        planned.stream()
            .filter(p -> p.status() == PlannedRow.Status.NEW)
            .map(BankImportService::toTransaction)
            .toList());
    return Result.of(planned);
  }

  private Set<String> existingKeys(Account account, List<BankRow> rows) {
    LocalDate first = rows.stream().map(BankRow::date).min(Comparator.naturalOrder()).orElseThrow();
    LocalDate last = rows.stream().map(BankRow::date).max(Comparator.naturalOrder()).orElseThrow();
    TransactionFilter window = TransactionFilter.between(first, last);
    Set<String> keys = new HashSet<>();
    for (Transaction transaction : transactionService.list(account, window)) {
      keys.add(transaction.matchKey());
    }
    return keys;
  }

  private Map<String, Long> learnedCategories(Account account, List<BankRow> rows) {
    Set<String> payees = rows.stream().map(row -> normal(row.payee())).collect(Collectors.toSet());
    return transactionQueries.learnedCategories(account, payees);
  }

  private static Transaction toTransaction(PlannedRow planned) {
    BankRow row = planned.row();
    return Transaction.builder()
        .date(row.date())
        .payee(row.payee())
        .memo(row.memo())
        .amount(row.amount())
        .type(row.type())
        .category(planned.categoryId() == null ? null : Category.reference(planned.categoryId()))
        .build();
  }

  private static String key(BankRow row) {
    return Transaction.matchKey(row.date(), row.payee(), row.amount(), row.type());
  }

  private static String normal(String text) {
    return text.strip().toLowerCase(Locale.ROOT);
  }
}
