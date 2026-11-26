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
import java.nio.charset.StandardCharsets;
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
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.Account;
import me.t0fig.fintracker.model.Category;
import me.t0fig.fintracker.model.Tag;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionFilter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@Transactional
public class CSVImportExportService {

  public static final String NAME = "Name";
  public static final String CATEGORY = "Category";
  public static final String AMOUNT = "Amount";
  public static final String TAGS = "Tags";
  public static final String DESCRIPTION = "Description";
  public static final String DATE = "Date";
  private static final List<String> HEADER =
      List.of(NAME, CATEGORY, AMOUNT, TAGS, DESCRIPTION, DATE);
  private static final DateTimeFormatter WIRE_DATE =
      DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT);
  private static final Set<String> CSV_CONTENT_TYPES =
      Set.of("text/csv", "application/csv", "application/vnd.ms-excel");

  private final TransactionService transactionService;

  public CSVImportExportService(TransactionService transactionService) {
    this.transactionService = transactionService;
  }

  @Transactional(readOnly = true)
  public String export(
      Account account,
      LocalDate startDate,
      LocalDate endDate,
      Integer category,
      List<String> tags,
      BigDecimal minAmount,
      BigDecimal maxAmount,
      String fieldSeparator,
      Boolean includeHeader,
      Boolean encrypted,
      String password) {
    boolean encrypt = Boolean.TRUE.equals(encrypted);
    if (encrypt && password == null) {
      throw new InvalidInputException("No password was provided for file encryption!");
    }
    char separator = separator(fieldSeparator);
    StringWriter sw = new StringWriter();
    CsvWriter csvWriter = CsvWriter.builder().fieldSeparator(separator).build(sw);
    if (includeHeader == null || includeHeader) {
      csvWriter.writeRecord(HEADER);
    }
    transactionService
        .list(
            account, TransactionFilter.of(startDate, endDate, category, tags, minAmount, maxAmount))
        .forEach(
            transaction ->
                csvWriter.writeRecord(
                    transaction.getName(),
                    transaction.getCategory().name(),
                    transaction.getAmount().toPlainString(),
                    joinTags(transaction.getTags()),
                    transaction.getDescription(),
                    transaction.getDate().format(WIRE_DATE)));
    return encrypt ? encrypt(password, sw.toString()) : sw.toString();
  }

  public void importCSV(
      Account account,
      MultipartFile file,
      String fieldSeparator,
      Boolean encrypted,
      String password) {
    if (!looksLikeCsv(file)) {
      throw new InvalidInputException("The file type should be csv!");
    }
    String csv;
    try {
      csv = new String(file.getBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("The uploaded file could not be read!", e);
    }
    if (csv.startsWith("\uFEFF")) {
      csv = csv.substring(1);
    }
    if (Boolean.TRUE.equals(encrypted)) {
      if (password == null) {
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
        CsvRecord row = records.next();
        parsed.add(toTransaction(row, columns));
      }
      parsed.forEach(transaction -> transactionService.add(account, transaction));
    } catch (IOException e) {
      throw new UncheckedIOException("The CSV file could not be read!", e);
    }
  }

  private static boolean looksLikeCsv(MultipartFile file) {
    String type = file.getContentType();
    String name = file.getOriginalFilename();
    return (type != null && CSV_CONTENT_TYPES.contains(type.split(";")[0].trim()))
        || (name != null && name.toLowerCase().endsWith(".csv"));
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
          "CSV file does not contain correct headers! Expected " + String.join(", ", HEADER) + ".");
    }
    return columns;
  }

  private static Transaction toTransaction(CsvRecord row, Map<String, Integer> columns) {
    long line = row.getStartingLineNumber();
    try {
      String amount = field(row, columns, AMOUNT);
      return Transaction.builder()
          .name(field(row, columns, NAME))
          .category(Category.valueOf(field(row, columns, CATEGORY)))
          .amount(new BigDecimal(amount).setScale(2, RoundingMode.HALF_UP))
          .tags(splitTags(field(row, columns, TAGS)))
          .description(field(row, columns, DESCRIPTION))
          .date(LocalDate.parse(field(row, columns, DATE), WIRE_DATE))
          .build();
    } catch (IllegalArgumentException | DateTimeParseException | IndexOutOfBoundsException e) {
      throw new InvalidInputException(String.format("CSV line %d contains invalid data!", line), e);
    }
  }

  private static String field(CsvRecord row, Map<String, Integer> columns, String name) {
    return row.getField(columns.get(name));
  }

  static String joinTags(Set<Tag> tags) {
    return tags.stream()
        .map(tag -> tag.getName().replace("\\", "\\\\").replace("-", "\\-"))
        .collect(Collectors.joining("-"));
  }

  static Set<Tag> splitTags(String field) {
    Set<Tag> tags = new LinkedHashSet<>();
    StringBuilder current = new StringBuilder();
    for (int i = 0; i < field.length(); i++) {
      char c = field.charAt(i);
      if (c == '\\' && i + 1 < field.length()) {
        current.append(field.charAt(++i));
      } else if (c == '-') {
        addTag(tags, current);
      } else {
        current.append(c);
      }
    }
    addTag(tags, current);
    return tags;
  }

  private static void addTag(Set<Tag> tags, StringBuilder name) {
    if (!name.isEmpty() && tags.stream().noneMatch(t -> t.getName().contentEquals(name))) {
      tags.add(new Tag(name.toString()));
    }
    name.setLength(0);
  }
}
