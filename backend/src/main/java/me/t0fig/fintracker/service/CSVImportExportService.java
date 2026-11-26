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
import org.springframework.stereotype.Service;

@Service
public class CSVImportExportService {

  private static final String NAME = "Name";
  private static final String CATEGORY = "Category";
  private static final String AMOUNT = "Amount";
  private static final String TAGS = "Tags";
  private static final String DESCRIPTION = "Description";
  private static final String DATE = "Date";
  private static final List<String> HEADER =
      List.of(NAME, CATEGORY, AMOUNT, TAGS, DESCRIPTION, DATE);
  private static final DateTimeFormatter FILE_DATE =
      DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
  private static final String UTF8_BOM = "\uFEFF";
  private static final char FORMULA_GUARD = '\'';
  private static final String GUARDED_PREFIXES = "=+-@\t\r" + FORMULA_GUARD;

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
      writer.writeRecord(HEADER);
    }
    for (Transaction transaction : transactionService.list(account, filter)) {
      writer.writeRecord(
          guardFormula(transaction.getName()),
          transaction.getCategory().name(),
          transaction.getAmount().toPlainString(),
          guardFormula(joinTags(transaction.getTags())),
          guardFormula(transaction.getDescription()),
          transaction.getDate().format(FILE_DATE));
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
      Map<String, Integer> columns = columns(records.next().getFields());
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

  private static Map<String, Integer> columns(List<String> header) {
    Map<String, Integer> columns = new HashMap<>();
    for (int i = 0; i < header.size(); i++) {
      columns.put(header.get(i).trim(), i);
    }
    if (!columns.keySet().containsAll(HEADER)) {
      throw new InvalidInputException(
          "CSV file does not contain correct headers! Expected " + String.join(", ", HEADER) + "!");
    }
    return columns;
  }

  private static Transaction toTransaction(CsvRecord row, Map<String, Integer> columns) {
    long line = row.getStartingLineNumber();
    if (row.getFieldCount() < HEADER.size()) {
      throw new InvalidInputException(String.format("CSV line %d has missing fields!", line));
    }
    return Transaction.builder()
        .name(unguardFormula(field(row, columns, NAME)))
        .category(parse(line, CATEGORY, field(row, columns, CATEGORY), Category::valueOf))
        .amount(
            parse(
                line,
                AMOUNT,
                field(row, columns, AMOUNT),
                amount -> new BigDecimal(amount).setScale(2, RoundingMode.HALF_UP)))
        .tags(splitTags(unguardFormula(field(row, columns, TAGS))))
        .description(unguardFormula(field(row, columns, DESCRIPTION)))
        .date(
            parse(line, DATE, field(row, columns, DATE), date -> LocalDate.parse(date, FILE_DATE)))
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

  private static String field(CsvRecord row, Map<String, Integer> columns, String name) {
    return row.getField(columns.get(name));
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
