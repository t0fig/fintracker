package me.t0fig.fintracker.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.CategoryKind;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import org.openpdf.text.pdf.BaseFont;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextRenderer;

@Service
public class ReportService {

  static final int MAX_ROWS = 5000;
  private static final List<String> FONTS =
      List.of("/fonts/NotoSans-Regular.ttf", "/fonts/NotoSans-Bold.ttf");
  private static final DateTimeFormatter DISPLAY_DATE =
      DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US);
  private static final String NONE = "none";

  private final TemplateEngine templateEngine;
  private final TransactionService transactionService;
  private final CategoryService categoryService;

  public ReportService(
      TemplateEngine templateEngine,
      TransactionService transactionService,
      CategoryService categoryService) {
    this.templateEngine = templateEngine;
    this.transactionService = transactionService;
    this.categoryService = categoryService;
  }

  public byte[] generateReport(Account account, TransactionFilter filter) {
    List<Transaction> transactions = transactionService.list(account, filter);
    if (transactions.size() > MAX_ROWS) {
      throw new InvalidInputException(
          String.format("A report can hold at most %d transactions, narrow the filter!", MAX_ROWS));
    }
    List<Transaction> counted = transactions.stream().filter(ReportService::counted).toList();
    List<Transaction> expenses =
        counted.stream().filter(t -> t.getType() == TransactionType.EXPENSE).toList();
    BigDecimal income = sumOf(counted, TransactionType.INCOME);
    BigDecimal spending = sumOf(counted, TransactionType.EXPENSE);

    Context context = new Context();
    context.setVariable("transactions", transactions.stream().map(ReportRow::new).toList());
    context.setVariable("time_period", describePeriod(filter));
    context.setVariable("types", filter.type() == null ? "all" : label(filter.type()));
    context.setVariable("categories", describeCategories(account, filter));
    context.setVariable("tags", filter.tags() == null ? NONE : String.join(", ", filter.tags()));
    context.setVariable("amount", describeAmount(filter));
    context.setVariable("search", filter.query() == null ? NONE : filter.query());
    context.setVariable("income", income);
    context.setVariable("spending", spending);
    context.setVariable("saved", income.subtract(spending));
    context.setVariable("spending_by_category", spendingByCategory(expenses, spending));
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
                    .flatMap(t ->
                        t.getTags().stream().map(tag -> Map.entry(tag.getName(), t.getAmount())))),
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

    return renderPdf(templateEngine.process("report.html", context));
  }

  private static byte[] renderPdf(String html) {
    ByteArrayOutputStream pdf = new ByteArrayOutputStream();
    ITextRenderer renderer = new ITextRenderer();
    try {
      for (String font : FONTS) {
        renderer
            .getFontResolver()
            .addFont(
                ReportService.class.getResource(font).toExternalForm(),
                BaseFont.IDENTITY_H,
                BaseFont.EMBEDDED);
      }
    } catch (IOException e) {
      throw new UncheckedIOException("The report fonts could not be loaded!", e);
    }
    renderer.setDocumentFromString(html);
    renderer.layout();
    renderer.createPDF(pdf);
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
        .map(t -> t.getPayee() + ", " + t.getDate().format(DISPLAY_DATE) + ", " + t.getAmount())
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

  private static boolean counted(Transaction transaction) {
    return transaction.getCategory() == null
        || transaction.getCategory().getKind() != CategoryKind.TRANSFER;
  }

  private static BigDecimal sumOf(List<Transaction> transactions, TransactionType type) {
    return transactions.stream()
        .filter(transaction -> transaction.getType() == type)
        .map(Transaction::getAmount)
        .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
  }

  private static String label(TransactionType type) {
    return type == TransactionType.INCOME ? "Income" : "Spending";
  }

  private static String categoryName(Transaction transaction) {
    return transaction.getCategory() == null
        ? Category.UNCATEGORISED
        : transaction.getCategory().getName();
  }

  private String describeCategories(Account account, TransactionFilter filter) {
    if (!filter.filtersCategories()) {
      return "all";
    }
    Stream<String> named =
        categoryService.getAllByAccount(account).stream()
            .filter(category -> filter.categoryIds().contains(category.getId()))
            .map(Category::getName);
    return Stream.concat(
            named, filter.uncategorised() ? Stream.of(Category.UNCATEGORISED) : Stream.empty())
        .collect(Collectors.joining(", "));
  }

  private static List<CategoryShare> spendingByCategory(
      List<Transaction> expenses, BigDecimal spending) {
    return spentBy(expenses.stream().map(t -> Map.entry(categoryName(t), t.getAmount())))
        .entrySet()
        .stream()
        .sorted(
            Entry.<String, BigDecimal>comparingByValue()
                .reversed()
                .thenComparing(Entry.comparingByKey()))
        .map(e ->
            new CategoryShare(
                e.getKey(),
                e.getValue().setScale(2, RoundingMode.HALF_UP),
                e.getValue()
                        .multiply(BigDecimal.valueOf(100))
                        .divide(spending, 0, RoundingMode.HALF_UP)
                    + "%"))
        .toList();
  }

  public record CategoryShare(String name, BigDecimal amount, String share) {}

  public record ReportRow(
      String payee,
      String type,
      String category,
      BigDecimal amount,
      String tags,
      String memo,
      String date) {

    ReportRow(Transaction transaction) {
      this(
          transaction.getPayee(),
          label(transaction.getType()),
          transaction.getCategory() == null ? "" : transaction.getCategory().getName(),
          transaction.getAmount(),
          transaction.getTags().stream().map(Tag::getName).collect(Collectors.joining(", ")),
          transaction.getMemo(),
          transaction.getDate().format(DISPLAY_DATE));
    }
  }
}
