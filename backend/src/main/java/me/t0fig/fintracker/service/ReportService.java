package me.t0fig.fintracker.service;

import com.itextpdf.html2pdf.HtmlConverter;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

@Service
public class ReportService {

  static final int MAX_ROWS = 5000;
  private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
  private static final String NONE = "none";

  private final TemplateEngine templateEngine;
  private final TransactionService transactionService;

  public ReportService(TemplateEngine templateEngine, TransactionService transactionService) {
    this.templateEngine = templateEngine;
    this.transactionService = transactionService;
  }

  public byte[] generateReport(Account account, TransactionFilter filter) {
    List<Transaction> transactions = transactionService.list(account, filter);
    if (transactions.size() > MAX_ROWS) {
      throw new InvalidInputException(
          String.format("A report can hold at most %d transactions, narrow the filter!", MAX_ROWS));
    }
    List<Transaction> expenses =
        transactions.stream().filter(t -> t.getCategory() == Category.EXPENSE).toList();
    BigDecimal income = sumOf(transactions, Category.INCOME);
    BigDecimal spending = sumOf(transactions, Category.EXPENSE);

    Context context = new Context();
    context.setVariable("transactions", transactions.stream().map(ReportRow::new).toList());
    context.setVariable("time_period", describePeriod(filter));
    context.setVariable("categories", filter.category() == null ? "all" : label(filter.category()));
    context.setVariable("tags", filter.tags() == null ? NONE : String.join(", ", filter.tags()));
    context.setVariable("amount", describeAmount(filter));
    context.setVariable("income", income);
    context.setVariable("spending", spending);
    context.setVariable("saved", income.subtract(spending));
    context.setVariable("biggest_spending", biggestSpending(expenses));
    context.setVariable(
        "days_by_amount",
        topFive(
            spentBy(expenses.stream().map(t -> Map.entry(t.getDate(), t.getAmount()))),
            day -> day.format(DISPLAY_DATE),
            amount -> "spent " + amount));
    context.setVariable(
        "tags_by_amount",
        topFive(
            spentBy(
                expenses.stream()
                    .flatMap(
                        t ->
                            t.getTags().stream()
                                .map(tag -> Map.entry(tag.getName(), t.getAmount())))),
            Function.identity(),
            amount -> "spent " + amount));
    context.setVariable(
        "tags_by_frequency",
        topFive(
            transactions.stream()
                .flatMap(t -> t.getTags().stream())
                .collect(Collectors.groupingBy(Tag::getName, Collectors.counting())),
            Function.identity(),
            count -> count == 1 ? "1 time" : count + " times"));

    ByteArrayOutputStream pdf = new ByteArrayOutputStream();
    HtmlConverter.convertToPdf(templateEngine.process("report.html", context), pdf);
    return pdf.toByteArray();
  }

  private static String describePeriod(TransactionFilter filter) {
    if (filter.start() != null && filter.end() != null) {
      return filter.start().format(DISPLAY_DATE) + " - " + filter.end().format(DISPLAY_DATE);
    }
    if (filter.start() != null) {
      return "since " + filter.start().format(DISPLAY_DATE);
    }
    if (filter.end() != null) {
      return "until " + filter.end().format(DISPLAY_DATE);
    }
    return "all time";
  }

  private static String describeAmount(TransactionFilter filter) {
    if (filter.min() != null && filter.max() != null) {
      return filter.min() + " - " + filter.max();
    }
    if (filter.min() != null) {
      return ">= " + filter.min();
    }
    if (filter.max() != null) {
      return "<= " + filter.max();
    }
    return NONE;
  }

  private static String biggestSpending(List<Transaction> expenses) {
    return expenses.stream()
        .max(Comparator.comparing(Transaction::getAmount))
        .map(t -> t.getName() + ", " + t.getDate().format(DISPLAY_DATE) + ", " + t.getAmount())
        .orElse(NONE);
  }

  private static <K> Map<K, BigDecimal> spentBy(Stream<Entry<K, BigDecimal>> amounts) {
    return amounts.collect(
        Collectors.groupingBy(
            Entry::getKey, Collectors.reducing(BigDecimal.ZERO, Entry::getValue, BigDecimal::add)));
  }

  private static <K, V extends Comparable<V>> String topFive(
      Map<K, V> totals, Function<K, String> name, Function<V, String> describe) {
    if (totals.isEmpty()) {
      return NONE;
    }
    return totals.entrySet().stream()
        .sorted(Entry.<K, V>comparingByValue().reversed())
        .limit(5)
        .map(e -> name.apply(e.getKey()) + " (" + describe.apply(e.getValue()) + ")")
        .collect(Collectors.joining(", "));
  }

  private static BigDecimal sumOf(List<Transaction> transactions, Category category) {
    return transactions.stream()
        .filter(transaction -> transaction.getCategory() == category)
        .map(Transaction::getAmount)
        .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
  }

  private static String label(Category category) {
    return category == Category.INCOME ? "Income" : "Expense";
  }

  public record ReportRow(
      String name,
      String category,
      BigDecimal amount,
      String tags,
      String description,
      String date) {

    ReportRow(Transaction transaction) {
      this(
          transaction.getName(),
          label(transaction.getCategory()),
          transaction.getAmount(),
          transaction.getTags().stream().map(Tag::getName).collect(Collectors.joining(", ")),
          transaction.getDescription(),
          transaction.getDate().format(DISPLAY_DATE));
    }
  }
}
