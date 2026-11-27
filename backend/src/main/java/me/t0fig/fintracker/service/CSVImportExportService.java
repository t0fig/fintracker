package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.utility.CryptoUtilAesGcm.decrypt;
import static me.t0fig.fintracker.utility.CryptoUtilAesGcm.encrypt;

import de.siegmar.fastcsv.reader.CsvReader;
import de.siegmar.fastcsv.reader.CsvRecord;
import de.siegmar.fastcsv.writer.CsvWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import me.t0fig.fintracker.model.TransactionType;
import org.springframework.stereotype.Service;

@Service
public class CSVImportExportService {

  private static final String DATE = "Date";
  private static final String PAYEE = "Payee";
  private static final String TYPE = "Type";
  private static final String CATEGORY = "Category";
  private static final String AMOUNT = "Amount";
  private static final String TAGS = "Tags";
  private static final String MEMO = "Memo";
  private static final Layout CURRENT =
      new Layout(
          List.of(DATE, PAYEE, TYPE, CATEGORY, AMOUNT, TAGS, MEMO), PAYEE, TYPE, CATEGORY, MEMO);
  private static final Layout LEGACY =
      new Layout(
          List.of("Name", "Category", AMOUNT, TAGS, "Description", DATE),
          "Name",
          "Category",
          null,
          "Description");
  private static final DateTimeFormatter FILE_DATE =
      DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
  private static final String UTF8_BOM = "\uFEFF";
  private static final char FORMULA_GUARD = '\'';
  private static final String GUARDED_PREFIXES = "=+-@\t\r" + FORMULA_GUARD;

  private record Layout(
      List<String> header, String payee, String type, String category, String memo) {}

  private record Columns(Layout layout, Map<String, Integer> index) {

    String get(CsvRecord row, String name) {
      return row.getField(index.get(name));
    }
  }

  private final TransactionService transactionService;

  public CSVImportExportService(TransactionService transactionService) {
    this.transactionService = transactionService;
  }

  public String export(
      Account account,
      TransactionFilter filter,
      String fieldSeparator,
      Boolean includeHeader,
      Boolean encrypted,
      String password) {
    boolean encrypt = Boolean.TRUE.equals(encrypted);
    if (encrypt && (password == null || password.isBlank())) {
      throw new InvalidInputException("No password was provided for file encryption!");
    }
    char separator = separator(fieldSeparator);
    StringWriter csv = new StringWriter();
    CsvWriter writer = CsvWriter.builder().fieldSeparator(separator).build(csv);
    if (includeHeader == null || includeHeader) {
      writer.writeRecord(CURRENT.header());
    }
    for (Transaction transaction : transactionService.list(account, filter)) {
      writer.writeRecord(
          transaction.getDate().format(FILE_DATE),
          guardFormula(transaction.getPayee()),
          transaction.getType().wire(),
          transaction.getCategory() == null
              ? ""
              : guardFormula(transaction.getCategory().getName()),
          transaction.getAmount().toPlainString(),
          guardFormula(joinTags(transaction.getTags())),
          guardFormula(transaction.getMemo()));
    }
    return encrypt ? encrypt(password, csv.toString()) : csv.toString();
  }

  public void importCSV(
      Account account, String content, String fieldSeparator, Boolean encrypted, String password) {
    String csv = content.startsWith(UTF8_BOM) ? content.substring(UTF8_BOM.length()) : content;
    if (Boolean.TRUE.equals(encrypted)) {
      if (password == null || password.isBlank()) {
        throw new InvalidInputException("No password was provided for the encrypted file!");
      }
      csv = decrypt(password, csv);
    }
    char separator = separator(fieldSeparator);
    try (CsvReader<CsvRecord> reader =
        CsvReader.builder().fieldSeparator(separator).ofCsvRecord(csv)) {
      Iterator<CsvRecord> records = reader.iterator();
      if (!records.hasNext()) {
        throw new InvalidInputException("The CSV file is empty!");
      }
      Columns columns = columns(records.next().getFields());
      List<Transaction> parsed = new ArrayList<>();
      while (records.hasNext()) {
        parsed.add(toTransaction(records.next(), columns));
      }
      transactionService.addAll(account, parsed);
    } catch (IOException e) {
      throw new UncheckedIOException("The CSV file could not be read!", e);
    }
  }

  private static char separator(String fieldSeparator) {
    String value = fieldSeparator == null ? "," : fieldSeparator;
    if (value.length() != 1 || "\"\n\r\\".contains(value)) {
      throw new InvalidInputException(
          "Field separator must be a single character other than a quote, a backslash or a line"
              + " break!");
    }
    return value.charAt(0);
  }

  private static Columns columns(List<String> header) {
    Map<String, Integer> index = new HashMap<>();
    for (int i = 0; i < header.size(); i++) {
      index.put(header.get(i).trim(), i);
    }
    for (Layout layout : List.of(CURRENT, LEGACY)) {
      if (index.keySet().containsAll(layout.header())) {
        return new Columns(layout, index);
      }
    }
    throw new InvalidInputException(
        "CSV file does not contain correct headers! Expected "
            + String.join(", ", CURRENT.header())
            + "!");
  }

  private static Transaction toTransaction(CsvRecord row, Columns columns) {
    long line = row.getStartingLineNumber();
    Layout layout = columns.layout();
    if (row.getFieldCount() < layout.header().size()) {
      throw new InvalidInputException(String.format("CSV line %d has missing fields!", line));
    }
    String category =
        layout.category() == null
            ? ""
            : unguardFormula(columns.get(row, layout.category())).strip();
    return Transaction.builder()
        .payee(unguardFormula(columns.get(row, layout.payee())))
        .type(
            parse(line, layout.type(), columns.get(row, layout.type()), TransactionType::fromFile))
        .category(category.isEmpty() ? null : Category.named(category))
        .amount(
            parse(
                line,
                AMOUNT,
                columns.get(row, AMOUNT),
                amount -> new BigDecimal(amount).setScale(2, RoundingMode.HALF_UP)))
        .tags(splitTags(unguardFormula(columns.get(row, TAGS))))
        .memo(unguardFormula(columns.get(row, layout.memo())))
        .date(parse(line, DATE, columns.get(row, DATE), date -> LocalDate.parse(date, FILE_DATE)))
        .build();
  }

  private static <T> T parse(
      long line, String fieldName, String value, Function<String, T> parser) {
    try {
      return parser.apply(value);
    } catch (IllegalArgumentException | DateTimeParseException e) {
      throw new InvalidInputException(
          String.format("CSV line %d has an invalid %s!", line, fieldName), e);
    }
  }

  static String guardFormula(String cell) {
    return !cell.isEmpty() && GUARDED_PREFIXES.indexOf(cell.charAt(0)) >= 0
        ? FORMULA_GUARD + cell
        : cell;
  }

  static String unguardFormula(String cell) {
    return cell.length() > 1
            && cell.charAt(0) == FORMULA_GUARD
            && GUARDED_PREFIXES.indexOf(cell.charAt(1)) >= 0
        ? cell.substring(1)
        : cell;
  }

  static String joinTags(Set<Tag> tags) {
    return tags.stream()
        .map(tag -> tag.getName().replace("\\", "\\\\").replace("-", "\\-"))
        .collect(Collectors.joining("-"));
  }

  static Set<Tag> splitTags(String field) {
    Set<String> names = new LinkedHashSet<>();
    StringBuilder current = new StringBuilder();
    for (int i = 0; i < field.length(); i++) {
      char c = field.charAt(i);
      if (c == '\\' && i + 1 < field.length()) {
        current.append(field.charAt(++i));
      } else if (c == '-') {
        addName(names, current);
      } else {
        current.append(c);
      }
    }
    addName(names, current);
    return names.stream().map(Tag::new).collect(Collectors.toCollection(LinkedHashSet::new));
  }

  private static void addName(Set<String> names, StringBuilder name) {
    if (!name.isEmpty()) {
      names.add(name.toString());
    }
    name.setLength(0);
  }
}
