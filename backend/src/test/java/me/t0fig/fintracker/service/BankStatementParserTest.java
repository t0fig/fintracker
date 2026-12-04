package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
import me.t0fig.fintracker.model.BankStatement;
import me.t0fig.fintracker.model.SkippedRow;
import me.t0fig.fintracker.model.TransactionType;
import org.junit.jupiter.api.Test;

class BankStatementParserTest {

  private static final String DECIMAL_COMMA =
      """
      \uFEFFBooking date;Payee;Reference;Amount (EUR)
      03.11.2026;Corner Market;Card 1234;-64,20
      01.11.2026;Employer Inc;Salary November;3.200,00
      02.11.2026;Bank;Interest;0,00
      """;

  private static final String DEBIT_CREDIT =
      """
      Date,Description,Money Out,Money In,Balance
      2026-11-05,"Amtrak, Boston",39.90,,1000.00
      2026-11-06,Refund,,12.50,1012.50
      """;

  @Test
  void separatorAndMappingAreGuessedForASemicolonStatement() {
    char separator = BankStatementParser.detectSeparator(DECIMAL_COMMA);
    BankStatementParser.Table table = BankStatementParser.read(DECIMAL_COMMA, separator);

    BankMapping guess = BankStatementParser.guess(table, separator);

    assertThat(separator).isEqualTo(';');
    assertThat(guess)
        .isEqualTo(
            new BankMapping(
                ';',
                1,
                "Booking date",
                BankDateFormat.DAY_MONTH_YEAR_DOT,
                "Payee",
                "Reference",
                "Amount (EUR)",
                null,
                null,
                null,
                List.of(),
                true,
                false));
  }

  @Test
  void anAmountOfABillionOrMoreIsSkippedWithItsLine() {
    String csv = "Date;Payee;Amount\n03.11.2026;Lottery;1.000.000.000,00\n03.11.2026;Shop;-1,00\n";
    BankStatementParser.Table table = BankStatementParser.read(csv, ';');

    BankStatement statement =
        BankStatementParser.parse(table, BankStatementParser.guess(table, ';'));

    assertThat(statement.rows()).extracting(BankRow::payee).containsExactly("Shop");
    assertThat(statement.skipped())
        .containsExactly(new SkippedRow(2, "1.000.000.000,00 is 1000000000 or more"));
  }

  @Test
  void aPreambleBeforeTheHeaderIsFoundAndLeftOut() {
    String csv =
        """
        Kontoauszug Girokonto
        Konto;DE12 3456;EUR

        Booking date;Payee;Amount
        03.11.2026;Corner Market;-64,20
        04.11.2026;Kiosk;-2,00
        """;
    char separator = BankStatementParser.detectSeparator(csv);
    List<BankStatementParser.Line> lines = BankStatementParser.lines(csv, separator);

    BankStatementParser.Table table =
        BankStatementParser.table(lines, BankStatementParser.guessHeader(lines));

    assertThat(separator).isEqualTo(';');
    assertThat(table.header()).containsExactly("Booking date", "Payee", "Amount");
    assertThat(table.rows()).extracting(BankStatementParser.Line::number).containsExactly(5, 6);
    assertThat(BankStatementParser.parse(table, BankStatementParser.guess(table, separator)).rows())
        .extracting(BankRow::payee)
        .containsExactly("Corner Market", "Kiosk");
  }

  @Test
  void theFirstLineIsTheHeaderWhenNoLineIsFollowedByData() {
    List<BankStatementParser.Line> lines = BankStatementParser.lines("a;b\nc;d\n", ';');

    assertThat(BankStatementParser.guessHeader(lines)).isEqualTo(1);
  }

  @Test
  void aDataRowWithABadDateIsNotTakenForTheHeader() {
    List<BankStatementParser.Line> lines =
        BankStatementParser.lines(
            "Date;Payee;Amount\n31.02.2026;Shop;1\n01.11.2026;Kiosk;2\n", ';');

    assertThat(BankStatementParser.guessHeader(lines)).isEqualTo(1);
  }

  @Test
  void aChosenHeaderLineMustBeInTheFile() {
    List<BankStatementParser.Line> lines = BankStatementParser.lines("a;b\nc;d\n", ';');

    assertThatThrownBy(() -> BankStatementParser.table(lines, 9))
        .hasMessage("The file has no line 9!");
  }

  @Test
  void twoDigitYearsAndSingleDigitDaysAndMonthsAreRead() {
    BankStatementParser.Table table =
        BankStatementParser.read(
            "Date;Payee;Amount\n3.11.26;Shop;-1,00\n15.1.26;Kiosk;-2,00\n03.11.2026;Late;-3,00\n",
            ';');
    BankMapping guess = BankStatementParser.guess(table, ';');

    BankStatement statement = BankStatementParser.parse(table, guess);

    assertThat(guess.dateFormat()).isEqualTo(BankDateFormat.DAY_MONTH_SHORT_YEAR_DOT);
    assertThat(statement.rows())
        .extracting(BankRow::date)
        .containsExactly(LocalDate.of(2026, 11, 3), LocalDate.of(2026, 1, 15));
    assertThat(statement.skipped()).containsExactly(new SkippedRow(4, "03.11.2026 is not a date"));
    assertThat(BankDateFormat.DAY_MONTH_YEAR_DOT.parse("3.1.2026"))
        .contains(LocalDate.of(2026, 1, 3));
    assertThat(BankDateFormat.MONTH_DAY_SHORT_YEAR_SLASH.parse("1/3/26"))
        .contains(LocalDate.of(2026, 1, 3));
    assertThat(BankDateFormat.ISO.parse("2026-1-3")).contains(LocalDate.of(2026, 1, 3));
  }

  @Test
  void theLayoutIgnoresCaseAndSpacingButNotTheSeparator() {
    assertThat(BankStatementParser.layout(';', List.of(" Date ", "PAYEE")))
        .isEqualTo(BankStatementParser.layout(';', List.of("date", "payee")))
        .isNotEqualTo(BankStatementParser.layout(',', List.of("date", "payee")));
  }

  @Test
  void aStatementKnowsItsLayoutAndHeaderLineAndMatchesColumnsWhateverTheirCase() {
    BankStatementParser.Table table =
        BankStatementParser.read("Kontoauszug\nDATE;Payee;Amount\n03.11.2026;Shop;-1,00\n", ';');
    BankMapping saved =
        new BankMapping(
            ';',
            null,
            "Date",
            BankDateFormat.DAY_MONTH_YEAR_DOT,
            "payee",
            null,
            "Amount",
            null,
            null,
            null,
            List.of(),
            true,
            false);

    BankStatement statement = BankStatementParser.parse(table, saved);

    assertThat(statement.layout())
        .isEqualTo(BankStatementParser.layout(';', List.of("date", "payee", "amount")));
    assertThat(statement.mapping().headerRow()).isEqualTo(2);
    assertThat(statement.rows()).extracting(BankRow::payee).containsExactly("Shop");
  }

  @Test
  void unknownHeaderNamesAreGuessedFromTheValues() {
    BankStatementParser.Table table =
        BankStatementParser.read(
            "Buchungstag;Empfaenger;Verwendungszweck;Betrag\n"
                + "04.12.2026;Corner Market;Card 1234;-23,40\n"
                + "02.12.2026;Pharmacy;Card 1234;-12,99\n",
            ';');

    BankMapping guess = BankStatementParser.guess(table, ';');

    assertThat(guess.dateColumn()).isEqualTo("Buchungstag");
    assertThat(guess.amountColumn()).isEqualTo("Betrag");
    assertThat(guess.payeeColumn()).isEqualTo("Empfaenger");
    assertThat(guess.decimalComma()).isTrue();
  }

  @Test
  void signedAmountsWithADecimalCommaBecomeTypedPositiveAmounts() {
    BankStatementParser.Table table = BankStatementParser.read(DECIMAL_COMMA, ';');

    assertThat(BankStatementParser.parse(table, BankStatementParser.guess(table, ';')).rows())
        .extracting(BankRow::date, BankRow::payee, BankRow::memo, BankRow::amount, BankRow::type)
        .containsExactly(
            tuple(
                LocalDate.of(2026, 11, 3),
                "Corner Market",
                "Card 1234",
                money("64.20"),
                TransactionType.EXPENSE),
            tuple(
                LocalDate.of(2026, 11, 1),
                "Employer Inc",
                "Salary November",
                money(3200),
                TransactionType.INCOME),
            tuple(LocalDate.of(2026, 11, 2), "Bank", "Interest", money(0), TransactionType.INCOME));
  }

  @Test
  void debitAndCreditColumnsAreGuessedAndCombined() {
    BankStatementParser.Table table = BankStatementParser.read(DEBIT_CREDIT, ',');
    BankMapping guess = BankStatementParser.guess(table, ',');

    assertThat(guess.debitColumn()).isEqualTo("Money Out");
    assertThat(guess.creditColumn()).isEqualTo("Money In");
    assertThat(guess.payeeColumn()).isEqualTo("Description");
    assertThat(BankStatementParser.parse(table, guess).rows())
        .extracting(BankRow::payee, BankRow::amount, BankRow::type)
        .containsExactly(
            tuple("Amtrak, Boston", money("39.90"), TransactionType.EXPENSE),
            tuple("Refund", money("12.50"), TransactionType.INCOME));
  }

  @Test
  void positiveCanMeanSpending() {
    String csv = "Date,Payee,Amount\n2026-11-05,Shop,25.00\n";
    BankStatementParser.Table table = BankStatementParser.read(csv, ',');
    BankMapping guess = BankStatementParser.guess(table, ',');
    BankMapping inverted =
        new BankMapping(
            ',',
            null,
            guess.dateColumn(),
            guess.dateFormat(),
            guess.payeeColumn(),
            null,
            guess.amountColumn(),
            null,
            null,
            null,
            List.of(),
            false,
            true);

    assertThat(BankStatementParser.parse(table, inverted).rows().getFirst().type())
        .isEqualTo(TransactionType.EXPENSE);
  }

  @Test
  void aSignColumnSaysWhichRowsAreSpending() {
    String csv =
        """
        Date;Payee;Amount;D/C
        03.11.2026;Shop;64,20;D
        04.11.2026;Employer;3.200,00;C
        05.11.2026;Refund desk;-5,00;debit
        """;
    BankStatementParser.Table table = BankStatementParser.read(csv, ';');
    BankMapping guess = BankStatementParser.guess(table, ';');
    BankMapping signed =
        new BankMapping(
            ';',
            1,
            guess.dateColumn(),
            guess.dateFormat(),
            guess.payeeColumn(),
            null,
            guess.amountColumn(),
            null,
            null,
            "D/C",
            List.of("D", "Debit"),
            true,
            true);

    assertThat(BankStatementParser.parse(table, signed).rows())
        .extracting(BankRow::payee, BankRow::amount, BankRow::type)
        .containsExactly(
            tuple("Shop", money("64.20"), TransactionType.EXPENSE),
            tuple("Employer", money(3200), TransactionType.INCOME),
            tuple("Refund desk", money("5.00"), TransactionType.EXPENSE));
  }

  @Test
  void aSignColumnNeedsTheValuesThatMeanSpending() {
    BankStatementParser.Table table =
        BankStatementParser.read("Date;Payee;Amount;D/C\n03.11.2026;Shop;1;D\n", ';');
    BankMapping noValues =
        new BankMapping(
            ';',
            1,
            "Date",
            BankDateFormat.DAY_MONTH_YEAR_DOT,
            "Payee",
            null,
            "Amount",
            null,
            null,
            "D/C",
            List.of(" "),
            false,
            false);

    assertThatThrownBy(() -> BankStatementParser.parse(table, noValues))
        .hasMessage("Enter the values that mean spending!");
  }

  @Test
  void amountsAcceptCurrencySignsTrailingMinusAndParentheses() {
    assertThat(BankStatementParser.number("€ 1.234,56", true))
        .hasValueSatisfying(value -> assertThat(value).isEqualByComparingTo("1234.56"));
    assertThat(BankStatementParser.number("12,50-", true))
        .hasValueSatisfying(value -> assertThat(value).isEqualByComparingTo("-12.50"));
    assertThat(BankStatementParser.number("(1,000.00)", false))
        .hasValueSatisfying(value -> assertThat(value).isEqualByComparingTo("-1000"));
    assertThat(BankStatementParser.number("EUR -3.80", false))
        .hasValueSatisfying(value -> assertThat(value).isEqualByComparingTo("-3.80"));
    assertThat(BankStatementParser.number("Saldo", false)).isEmpty();
  }

  @Test
  void aBadDateInTheMiddleIsListedAndTheRestParsed() {
    BankStatementParser.Table table =
        BankStatementParser.read(
            "Date;Payee;Amount\n03.11.2026;Shop;-1,00\n31.02.2026;Shop;-2,00\n"
                + "04.11.2026;Kiosk;Saldo\n05.11.2026;;-3,00\n06.11.2026;Cafe;-4,00\n",
            ';');

    BankStatement statement =
        BankStatementParser.parse(table, BankStatementParser.guess(table, ';'));

    assertThat(statement.rows())
        .extracting(BankRow::payee, BankRow::amount)
        .containsExactly(tuple("Shop", money("1.00")), tuple("Cafe", money("4.00")));
    assertThat(statement.skipped())
        .containsExactly(
            new SkippedRow(3, "31.02.2026 is not a date"),
            new SkippedRow(4, "Saldo is not an amount"),
            new SkippedRow(5, "no name"));
  }

  @Test
  void theNoteBecomesTheNameWhenTheNameIsEmpty() {
    BankStatementParser.Table table =
        BankStatementParser.read(
            "Date;Payee;Memo;Amount\n03.11.2026;;Card payment;-1,00\n04.11.2026;;;-2,00\n", ';');

    BankStatement statement =
        BankStatementParser.parse(table, BankStatementParser.guess(table, ';'));

    assertThat(statement.rows())
        .extracting(BankRow::payee, BankRow::memo)
        .containsExactly(tuple("Card payment", ""));
    assertThat(statement.skipped()).containsExactly(new SkippedRow(3, "no name"));
  }

  @Test
  void aFooterTotalIsSkippedAndLinesKeepTheirFileNumbers() {
    BankStatementParser.Table table =
        BankStatementParser.read(
            "Date;Payee;Amount\n03.11.2026;Shop;-1,00\n\n04.11.2026;\"Two\nlines\";-2,00\n"
                + "Total;;-3,00\n;;\n",
            ';');

    BankStatement statement =
        BankStatementParser.parse(table, BankStatementParser.guess(table, ';'));

    assertThat(statement.rows()).extracting(BankRow::payee).containsExactly("Shop", "Two lines");
    assertThat(statement.skipped()).containsExactly(new SkippedRow(6, "Total is not a date"));
  }

  @Test
  void aRowWithNeitherDateNorAmountSaysSo() {
    BankStatementParser.Table table =
        BankStatementParser.read("Date;Payee;Amount\n03.11.2026;Shop;-1,00\nPage 1 of 1;;\n", ';');

    assertThat(BankStatementParser.parse(table, BankStatementParser.guess(table, ';')).skipped())
        .containsExactly(new SkippedRow(3, "no date and no amount"));
  }

  @Test
  void aMappingWithoutAnAmountOrAKnownColumnIsRejected() {
    BankStatementParser.Table table =
        BankStatementParser.read("Date,Payee\n2026-11-05,Shop\n", ',');
    BankMapping noAmount =
        new BankMapping(
            ',',
            1,
            "Date",
            BankDateFormat.ISO,
            "Payee",
            null,
            null,
            null,
            null,
            null,
            List.of(),
            false,
            false);
    BankMapping unknown =
        new BankMapping(
            ',',
            1,
            "Date",
            BankDateFormat.ISO,
            "Who",
            null,
            "Payee",
            null,
            null,
            null,
            List.of(),
            false,
            false);

    assertThatThrownBy(() -> BankStatementParser.parse(table, noAmount))
        .hasMessage("Choose an amount column, or debit and credit columns!");
    assertThatThrownBy(() -> BankStatementParser.parse(table, unknown))
        .hasMessage("The file has no column Who!");
  }
}
