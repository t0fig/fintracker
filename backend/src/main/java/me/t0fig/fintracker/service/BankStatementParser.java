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
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.SkippedRow;
import me.t0fig.fintracker.model.Transaction;
import me.t0fig.fintracker.model.TransactionType;

public final class BankStatementParser {

  public static final String SEPARATORS = ",;\t";
  public static final int HEADER_CANDIDATES = 15;
  private static final String LAYOUT_JOINER = "\u001F";
  private static final int TEXT_LIMIT = 255;
  private static final BigDecimal MAX_AMOUNT = new BigDecimal(Transaction.MAX_AMOUNT);
  private static final String UTF8_BOM = "\uFEFF";
  private static final Pattern NUMBER_NOISE = Pattern.compile("[\\s\\u00A0'€$£¥]|[A-Z]{3}");
  private static final Pattern DECIMAL_COMMA = Pattern.compile(".*\\d,\\d{1,2}$");
  private static final Pattern MONEY_CELL = Pattern.compile(".*\\d[.,]\\d{2}\\)?-?$");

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

  public record Line(int number, List<String> cells) {}

  public record Table(int headerRow, List<String> header, List<Line> rows) {}

  private BankStatementParser() {}

  public static char detectSeparator(String content) {
    List<String> first = strip(content).lines().limit(HEADER_CANDIDATES).toList();
    char best = ',';
    long most = -1;
    for (char candidate : SEPARATORS.toCharArray()) {
      long count =
          first.stream().mapToLong(line -> line.chars().filter(c -> c == candidate).count()).sum();
      if (count > most) {
        most = count;
        best = candidate;
      }
    }
    return best;
  }

  public static Table read(String content, char separator) {
    return table(lines(content, separator), null);
  }

  public static List<Line> lines(String content, char separator) {
    if (SEPARATORS.indexOf(separator) < 0) {
      throw new InvalidInputException("Separator must be a comma, a semicolon or a tab!");
    }
    List<Line> records = new ArrayList<>();
    try (CsvReader<CsvRecord> reader =
        CsvReader.builder()
            .fieldSeparator(separator)
            .skipEmptyLines(true)
            .ofCsvRecord(strip(content))) {
      for (CsvRecord record : reader) {
        if (record.getFields().stream().anyMatch(field -> !field.isBlank())) {
          records.add(
              new Line(
                  (int) record.getStartingLineNumber(),
                  record.getFields().stream().map(String::strip).toList()));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("The CSV file could not be read!", e);
    }
    if (records.isEmpty()) {
      throw new InvalidInputException("The CSV file is empty!");
    }
    return records;
  }

  public static Table table(List<Line> lines, Integer headerRow) {
    int wanted = headerRow == null ? guessHeader(lines) : headerRow;
    for (int index = 0; index < lines.size(); index++) {
      if (lines.get(index).number() == wanted) {
        return new Table(wanted, lines.get(index).cells(), lines.subList(index + 1, lines.size()));
      }
    }
    throw new InvalidInputException(String.format("The file has no line %d!", wanted));
  }

  public static BankStatement statement(String content, BankMapping mapping) {
    return parse(table(lines(content, mapping.separator()), mapping.headerRow()), mapping);
  }

  public static int guessHeader(List<Line> lines) {
    List<Line> first = lines.subList(0, Math.min(HEADER_CANDIDATES, lines.size()));
    for (int index = 0; index + 1 < first.size(); index++) {
      List<String> header = first.get(index).cells();
      List<String> next = first.get(index + 1).cells();
      if (header.size() >= 2
          && next.size() == header.size()
          && header.stream().noneMatch(BankStatementParser::looksLikeDate)
          && header.stream().noneMatch(BankStatementParser::looksLikeAmount)
          && next.stream().anyMatch(BankStatementParser::looksLikeDate)
          && next.stream().anyMatch(BankStatementParser::looksLikeAmount)) {
        return first.get(index).number();
      }
    }
    return lines.getFirst().number();
  }

  private static boolean looksLikeDate(String value) {
    return anyDate(value).isPresent();
  }

  private static boolean looksLikeAmount(String value) {
    return !looksLikeDate(value)
        && value.chars().anyMatch(Character::isDigit)
        && (number(value, true).isPresent() || number(value, false).isPresent());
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
    if (amount == null && debit == null && credit == null) {
      amount =
          firstColumn(
                  table,
                  value -> looksLikeAmount(value) && MONEY_CELL.matcher(value.strip()).matches())
              .orElse(null);
    }
    String payee =
        named(header, PAYEE_NAMES)
            .or(() ->
                firstColumn(
                    table,
                    value ->
                        !looksLikeDate(value)
                            && !looksLikeAmount(value)
                            && value.chars().anyMatch(Character::isLetter)))
            .orElse(null);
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
        separator,
        table.headerRow(),
        date,
        format,
        payee,
        memo,
        amount,
        debit,
        credit,
        null,
        List.of(),
        decimalComma,
        false);
  }

  public static BankStatement parse(Table table, BankMapping mapping) {
    List<String> header = table.header();
    int date = required(header, mapping.dateColumn(), "date");
    int payee = required(header, mapping.payeeColumn(), "payee");
    Integer memo = optional(header, mapping.memoColumn());
    Integer amount = optional(header, mapping.amountColumn());
    Integer debit = optional(header, mapping.debitColumn());
    Integer credit = optional(header, mapping.creditColumn());
    Integer sign = optional(header, mapping.signColumn());
    Set<String> spending =
        mapping.spendingValues().stream()
            .map(value -> value.strip().toLowerCase(Locale.ROOT))
            .filter(value -> !value.isEmpty())
            .collect(Collectors.toSet());
    if (amount == null && debit == null && credit == null) {
      throw new InvalidInputException("Choose an amount column, or debit and credit columns!");
    }
    if (sign != null && amount == null) {
      throw new InvalidInputException("Choose the amount column the sign column belongs to!");
    }
    if (sign != null && spending.isEmpty()) {
      throw new InvalidInputException("Enter the values that mean spending!");
    }
    if (mapping.dateFormat() == null) {
      throw new InvalidInputException("Choose a date format!");
    }
    List<BankRow> rows = new ArrayList<>();
    List<SkippedRow> skipped = new ArrayList<>();
    for (Line source : table.rows()) {
      List<String> row = source.cells();
      String dateCell = cell(row, date);
      Optional<LocalDate> day = mapping.dateFormat().parse(dateCell);
      List<String> amountCells =
          amount != null
              ? List.of(cell(row, amount))
              : List.of(cell(row, credit), cell(row, debit));
      Optional<BigDecimal> signed =
          amount != null
              ? number(amountCells.get(0), mapping.decimalComma())
              : number(amountCells.get(0), mapping.decimalComma())
                  .flatMap(in ->
                      number(amountCells.get(1), mapping.decimalComma())
                          .map(out -> in.abs().subtract(out.abs())));
      String note = memo == null ? "" : limit(cell(row, memo));
      String named = limit(cell(row, payee));
      String name = named.isBlank() ? note : named;
      Optional<String> problem =
          problem(dateCell, day, amountCells, signed, name, mapping.decimalComma());
      if (problem.isPresent()) {
        skipped.add(new SkippedRow(source.number(), problem.get()));
        continue;
      }
      BigDecimal value = mapping.positiveIsSpending() ? signed.get().negate() : signed.get();
      TransactionType type = direction(value, sign == null ? null : cell(row, sign), spending);
      rows.add(new BankRow(day.get(), name, named.isBlank() ? "" : note, cents(value), type));
    }
    return new BankStatement(
        rows,
        skipped,
        layout(mapping.separator(), header),
        mapping.withHeaderRow(table.headerRow()));
  }

  public static String layout(char separator, List<String> header) {
    return separator
        + LAYOUT_JOINER
        + String.join(
            LAYOUT_JOINER,
            header.stream().map(cell -> cell.strip().toLowerCase(Locale.ROOT)).toList());
  }

  private static Optional<String> problem(
      String dateCell,
      Optional<LocalDate> day,
      List<String> amountCells,
      Optional<BigDecimal> signed,
      String name,
      boolean decimalComma) {
    boolean noAmount = signed.isEmpty() || amountCells.stream().allMatch(String::isBlank);
    if (day.isEmpty() && noAmount) {
      return Optional.of("no date and no amount");
    }
    if (day.isEmpty()) {
      return Optional.of(dateCell.isBlank() ? "no date" : dateCell + " is not a date");
    }
    if (signed.isEmpty()) {
      String bad =
          amountCells.stream()
              .filter(value -> number(value, decimalComma).isEmpty())
              .findFirst()
              .orElseThrow();
      return Optional.of(bad + " is not an amount");
    }
    if (name.isBlank()) {
      return Optional.of("no name");
    }
    if (cents(signed.get()).compareTo(MAX_AMOUNT) >= 0) {
      String text =
          String.join(" ", amountCells.stream().filter(value -> !value.isBlank()).toList());
      return Optional.of(text + " is " + Transaction.MAX_AMOUNT + " or more");
    }
    return Optional.empty();
  }

  private static TransactionType direction(
      BigDecimal value, String signCell, Set<String> spending) {
    boolean spent =
        signCell == null
            ? value.signum() < 0
            : spending.contains(signCell.toLowerCase(Locale.ROOT));
    return spent ? TransactionType.EXPENSE : TransactionType.INCOME;
  }

  private static BigDecimal cents(BigDecimal value) {
    return value.abs().setScale(2, RoundingMode.HALF_UP);
  }

  static Optional<BigDecimal> number(String value, boolean decimalComma) {
    String text = NUMBER_NOISE.matcher(value).replaceAll("");
    if (text.isEmpty()) {
      return Optional.of(BigDecimal.ZERO);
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
      return Optional.of(negative ? parsed.negate() : parsed);
    } catch (NumberFormatException e) {
      return Optional.empty();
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
      for (int i = 0; i < header.size() && index < 0; i++) {
        if (header.get(i).equalsIgnoreCase(name.strip())) {
          index = i;
        }
      }
    }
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
      if (values.stream().filter(test).count() * 2 > values.size()) {
        return Optional.of(column);
      }
    }
    return Optional.empty();
  }

  private static List<String> column(Table table, String name) {
    int index = table.header().indexOf(name);
    return table.rows().stream()
        .limit(20)
        .map(row -> cell(row.cells(), index))
        .filter(value -> !value.isBlank())
        .toList();
  }

  private static Optional<BankDateFormat> anyDate(String value) {
    return Arrays.stream(BankDateFormat.values())
        .filter(f -> f.parse(value).isPresent())
        .findFirst();
  }

  private static Optional<BankDateFormat> formatOf(List<String> values) {
    BankDateFormat best = null;
    long most = 0;
    for (BankDateFormat format : BankDateFormat.values()) {
      long count = values.stream().filter(v -> format.parse(v).isPresent()).count();
      if (count > most) {
        most = count;
        best = format;
      }
    }
    return Optional.ofNullable(best);
  }
}
