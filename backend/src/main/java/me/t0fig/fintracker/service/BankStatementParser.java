package me.t0fig.fintracker.service;

import de.siegmar.fastcsv.reader.CsvReader;
import de.siegmar.fastcsv.reader.CsvRecord;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;

public final class BankStatementParser {

  public static final String SEPARATORS = ",;\t";
  private static final int TEXT_LIMIT = 255;
  private static final BigDecimal MAX_AMOUNT = new BigDecimal(Transaction.MAX_AMOUNT);
  private static final String UTF8_BOM = "\uFEFF";
  private static final Pattern NUMBER_NOISE = Pattern.compile("[\\s\\u00A0'€$£¥]|[A-Z]{3}");
  private static final Pattern DECIMAL_COMMA = Pattern.compile(".*\\d,\\d{1,2}$");

  private static final List<String> DATE_NAMES =
      List.of("date", "booking date", "transaction date", "posting date", "value date");
  private static final List<String> PAYEE_NAMES =
      List.of(
          "payee", "name", "counterparty", "recipient", "beneficiary", "merchant", "description");
  private static final List<String> MEMO_NAMES =
      List.of("memo", "reference", "details", "notes", "note", "narrative");
  private static final List<String> AMOUNT_NAMES = List.of("amount", "value");
  private static final List<String> DEBIT_NAMES =
      List.of("debit", "withdrawal", "money out", "paid out", "out");
  private static final List<String> CREDIT_NAMES =
      List.of("credit", "deposit", "money in", "paid in", "in");

  public record Table(List<String> header, List<List<String>> rows) {}

  private BankStatementParser() {}

  public static char detectSeparator(String content) {
    String first = strip(content).lines().findFirst().orElse("");
    char best = ',';
    long most = -1;
    for (char candidate : SEPARATORS.toCharArray()) {
      long count = first.chars().filter(c -> c == candidate).count();
      if (count > most) {
        most = count;
        best = candidate;
      }
    }
    return best;
  }

  public static Table read(String content, char separator) {
    if (SEPARATORS.indexOf(separator) < 0) {
      throw new InvalidInputException("Separator must be a comma, a semicolon or a tab!");
    }
    List<List<String>> records = new ArrayList<>();
    try (CsvReader<CsvRecord> reader =
        CsvReader.builder()
            .fieldSeparator(separator)
            .skipEmptyLines(true)
            .ofCsvRecord(strip(content))) {
      for (CsvRecord record : reader) {
        if (record.getFields().stream().anyMatch(field -> !field.isBlank())) {
          records.add(record.getFields().stream().map(String::strip).toList());
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("The CSV file could not be read!", e);
    }
    if (records.isEmpty()) {
      throw new InvalidInputException("The CSV file is empty!");
    }
    return new Table(records.getFirst(), records.subList(1, records.size()));
  }

  public static BankMapping guess(Table table, char separator) {
    List<String> header = table.header();
    String date =
        named(header, DATE_NAMES)
            .or(() -> firstColumn(table, value -> anyDate(value).isPresent()))
            .orElse(null);
    BankDateFormat format =
        date == null
            ? BankDateFormat.ISO
            : formatOf(column(table, date)).orElse(BankDateFormat.ISO);
    String amount = named(header, AMOUNT_NAMES).orElse(null);
    String debit = amount == null ? named(header, DEBIT_NAMES).orElse(null) : null;
    String credit = amount == null ? named(header, CREDIT_NAMES).orElse(null) : null;
    String payee = named(header, PAYEE_NAMES).orElse(null);
    String memo = named(header, MEMO_NAMES).filter(name -> !name.equals(payee)).orElse(null);
    List<String> numbers = new ArrayList<>();
    for (String name : Arrays.asList(amount, debit, credit)) {
      if (name != null) {
        numbers.addAll(column(table, name));
      }
    }
    boolean decimalComma =
        numbers.stream().anyMatch(value -> DECIMAL_COMMA.matcher(value.strip()).matches());
    return new BankMapping(
        separator, date, format, payee, memo, amount, debit, credit, decimalComma, false);
  }

  public static List<BankRow> parse(Table table, BankMapping mapping) {
    List<String> header = table.header();
    int date = required(header, mapping.dateColumn(), "date");
    int payee = required(header, mapping.payeeColumn(), "payee");
    Integer memo = optional(header, mapping.memoColumn());
    Integer amount = optional(header, mapping.amountColumn());
    Integer debit = optional(header, mapping.debitColumn());
    Integer credit = optional(header, mapping.creditColumn());
    if (amount == null && debit == null && credit == null) {
      throw new InvalidInputException("Choose an amount column, or debit and credit columns!");
    }
    if (mapping.dateFormat() == null) {
      throw new InvalidInputException("Choose a date format!");
    }
    List<BankRow> rows = new ArrayList<>();
    for (int index = 0; index < table.rows().size(); index++) {
      List<String> row = table.rows().get(index);
      int line = index + 2;
      LocalDate day =
          mapping
              .dateFormat()
              .parse(cell(row, date))
              .orElseThrow(() ->
                  new InvalidInputException(String.format("Line %d has an invalid date!", line)));
      String name = limit(cell(row, payee));
      if (name.isBlank()) {
        throw new InvalidInputException(String.format("Line %d has no name!", line));
      }
      BigDecimal signed =
          amount != null
              ? number(cell(row, amount), mapping.decimalComma(), line)
              : number(cell(row, credit), mapping.decimalComma(), line)
                  .abs()
                  .subtract(number(cell(row, debit), mapping.decimalComma(), line).abs());
      if (mapping.positiveIsSpending()) {
        signed = signed.negate();
      }
      TransactionType type = signed.signum() < 0 ? TransactionType.EXPENSE : TransactionType.INCOME;
      if (signed.abs().compareTo(MAX_AMOUNT) >= 0) {
        throw new InvalidInputException(
            String.format("Line %d has an amount of %s or more!", line, Transaction.MAX_AMOUNT));
      }
      rows.add(
          new BankRow(
              day,
              name,
              memo == null ? "" : limit(cell(row, memo)),
              signed.abs().setScale(2, RoundingMode.HALF_UP),
              type));
    }
    return rows;
  }

  static BigDecimal number(String value, boolean decimalComma, int line) {
    String text = NUMBER_NOISE.matcher(value).replaceAll("");
    if (text.isEmpty()) {
      return BigDecimal.ZERO;
    }
    boolean negative = false;
    if (text.startsWith("(") && text.endsWith(")")) {
      negative = true;
      text = text.substring(1, text.length() - 1);
    }
    if (text.endsWith("-")) {
      negative = true;
      text = text.substring(0, text.length() - 1);
    }
    text = decimalComma ? text.replace(".", "").replace(',', '.') : text.replace(",", "");
    try {
      BigDecimal parsed = new BigDecimal(text);
      return negative ? parsed.negate() : parsed;
    } catch (NumberFormatException e) {
      throw new InvalidInputException(String.format("Line %d has an invalid amount!", line), e);
    }
  }

  private static String strip(String content) {
    return content.startsWith(UTF8_BOM) ? content.substring(UTF8_BOM.length()) : content;
  }

  private static String cell(List<String> row, int index) {
    return index < row.size() ? row.get(index) : "";
  }

  private static String limit(String text) {
    String clean = text.strip().replaceAll("\\s+", " ");
    return clean.length() > TEXT_LIMIT ? clean.substring(0, TEXT_LIMIT) : clean;
  }

  private static int required(List<String> header, String name, String field) {
    Integer index = optional(header, name);
    if (index == null) {
      throw new InvalidInputException(String.format("Choose the %s column!", field));
    }
    return index;
  }

  private static Integer optional(List<String> header, String name) {
    if (name == null || name.isBlank()) {
      return null;
    }
    int index = header.indexOf(name);
    if (index < 0) {
      throw new InvalidInputException(String.format("The file has no column %s!", name));
    }
    return index;
  }

  private static Optional<String> named(List<String> header, List<String> names) {
    for (String wanted : names) {
      for (String column : header) {
        String normalised = column.toLowerCase(Locale.ROOT).strip();
        if (normalised.equals(wanted) || normalised.startsWith(wanted + " ")) {
          return Optional.of(column);
        }
      }
    }
    return Optional.empty();
  }

  private static Optional<String> firstColumn(Table table, Predicate<String> test) {
    for (String column : table.header()) {
      List<String> values = column(table, column);
      if (!values.isEmpty() && values.stream().allMatch(test)) {
        return Optional.of(column);
      }
    }
    return Optional.empty();
  }

  private static List<String> column(Table table, String name) {
    int index = table.header().indexOf(name);
    return table.rows().stream()
        .limit(20)
        .map(row -> cell(row, index))
        .filter(value -> !value.isBlank())
        .toList();
  }

  private static Optional<BankDateFormat> anyDate(String value) {
    return Arrays.stream(BankDateFormat.values())
        .filter(f -> f.parse(value).isPresent())
        .findFirst();
  }

  private static Optional<BankDateFormat> formatOf(List<String> values) {
    return Arrays.stream(BankDateFormat.values())
        .filter(format ->
            !values.isEmpty() && values.stream().allMatch(v -> format.parse(v).isPresent()))
        .findFirst();
  }
}
