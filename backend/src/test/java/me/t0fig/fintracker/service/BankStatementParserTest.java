package me.t0fig.fintracker.service;

import static me.t0fig.fintracker.Money.money;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.model.BankRow;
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
                "Booking date",
                BankDateFormat.DAY_MONTH_YEAR_DOT,
                "Payee",
                "Reference",
                "Amount (EUR)",
                null,
                null,
                true,
                false));
  }

  @Test
  void anAmountTheLedgerCannotHoldIsRefusedWithItsLine() {
    String csv = "Date;Payee;Amount\n03.11.2026;Lottery;100.000.000.000.000.000,00\n";
    BankStatementParser.Table table = BankStatementParser.read(csv, ';');

    assertThatThrownBy(
            () -> BankStatementParser.parse(table, BankStatementParser.guess(table, ';')))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Line 2 has an amount of 100000000000000000 or more!");
  }

  @Test
  void signedAmountsWithADecimalCommaBecomeTypedPositiveAmounts() {
    BankStatementParser.Table table = BankStatementParser.read(DECIMAL_COMMA, ';');

    assertThat(BankStatementParser.parse(table, BankStatementParser.guess(table, ';')))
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
    assertThat(BankStatementParser.parse(table, guess))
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
            guess.dateColumn(),
            guess.dateFormat(),
            guess.payeeColumn(),
            null,
            guess.amountColumn(),
            null,
            null,
            false,
            true);

    assertThat(BankStatementParser.parse(table, inverted).getFirst().type())
        .isEqualTo(TransactionType.EXPENSE);
  }

  @Test
  void amountsAcceptCurrencySignsTrailingMinusAndParentheses() {
    assertThat(BankStatementParser.number("€ 1.234,56", true, 2)).isEqualByComparingTo("1234.56");
    assertThat(BankStatementParser.number("12,50-", true, 2)).isEqualByComparingTo("-12.50");
    assertThat(BankStatementParser.number("(1,000.00)", false, 2)).isEqualByComparingTo("-1000");
    assertThat(BankStatementParser.number("EUR -3.80", false, 2)).isEqualByComparingTo("-3.80");
  }

  @Test
  void aBadRowNamesItsLine() {
    BankStatementParser.Table table =
        BankStatementParser.read("Date,Payee,Amount\n2026-11-05,Shop,1\n2026-13-01,Shop,1\n", ',');

    assertThatThrownBy(
            () -> BankStatementParser.parse(table, BankStatementParser.guess(table, ',')))
        .isInstanceOf(InvalidInputException.class)
        .hasMessage("Line 3 has an invalid date!");
    assertThatThrownBy(() -> BankStatementParser.number("Saldo", false, 9))
        .hasMessage("Line 9 has an invalid amount!");
  }

  @Test
  void aMappingWithoutAnAmountOrAKnownColumnIsRejected() {
    BankStatementParser.Table table =
        BankStatementParser.read("Date,Payee\n2026-11-05,Shop\n", ',');
    BankMapping noAmount =
        new BankMapping(
            ',', "Date", BankDateFormat.ISO, "Payee", null, null, null, null, false, false);
    BankMapping unknown =
        new BankMapping(
            ',', "Date", BankDateFormat.ISO, "Who", null, "Payee", null, null, false, false);

    assertThatThrownBy(() -> BankStatementParser.parse(table, noAmount))
        .hasMessage("Choose an amount column, or debit and credit columns!");
    assertThatThrownBy(() -> BankStatementParser.parse(table, unknown))
        .hasMessage("The file has no column Who!");
  }
}
