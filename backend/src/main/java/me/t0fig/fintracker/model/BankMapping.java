package me.t0fig.fintracker.model;

public record BankMapping(
    char separator,
    String dateColumn,
    BankDateFormat dateFormat,
    String payeeColumn,
    String memoColumn,
    String amountColumn,
    String debitColumn,
    String creditColumn,
    boolean decimalComma,
    boolean positiveIsSpending) {}
