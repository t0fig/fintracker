package me.t0fig.fintracker.model;

import java.util.List;

public record BankMapping(
    char separator,
    Integer headerRow,
    String dateColumn,
    BankDateFormat dateFormat,
    String payeeColumn,
    String memoColumn,
    String amountColumn,
    String debitColumn,
    String creditColumn,
    String signColumn,
    List<String> spendingValues,
    boolean decimalComma,
    boolean positiveIsSpending) {

  public BankMapping withHeaderRow(Integer line) {
    return new BankMapping(
        separator,
        line,
        dateColumn,
        dateFormat,
        payeeColumn,
        memoColumn,
        amountColumn,
        debitColumn,
        creditColumn,
        signColumn,
        spendingValues,
        decimalComma,
        positiveIsSpending);
  }
}
