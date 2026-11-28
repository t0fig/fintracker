package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.service.BankStatementParser;

public record BankMappingDTO(
    @Schema(allowableValues = {",", ";", "\t"}) String separator,
    @JsonProperty("date_column") @Schema(types = {"string", "null"}) String dateColumn,
    @JsonProperty("date_format") BankDateFormat dateFormat,
    @JsonProperty("payee_column") @Schema(types = {"string", "null"}) String payeeColumn,
    @JsonProperty("memo_column") @Schema(types = {"string", "null"}) String memoColumn,
    @JsonProperty("amount_column") @Schema(types = {"string", "null"}) String amountColumn,
    @JsonProperty("debit_column") @Schema(types = {"string", "null"}) String debitColumn,
    @JsonProperty("credit_column") @Schema(types = {"string", "null"}) String creditColumn,
    @JsonProperty("decimal_comma") Boolean decimalComma,
    @JsonProperty("positive_is_spending") Boolean positiveIsSpending) {

  public static BankMappingDTO of(BankMapping mapping) {
    return new BankMappingDTO(
        String.valueOf(mapping.separator()),
        mapping.dateColumn(),
        mapping.dateFormat(),
        mapping.payeeColumn(),
        mapping.memoColumn(),
        mapping.amountColumn(),
        mapping.debitColumn(),
        mapping.creditColumn(),
        mapping.decimalComma(),
        mapping.positiveIsSpending());
  }

  public BankMapping toMapping() {
    return new BankMapping(
        separatorChar(separator),
        dateColumn,
        dateFormat,
        payeeColumn,
        memoColumn,
        amountColumn,
        debitColumn,
        creditColumn,
        Boolean.TRUE.equals(decimalComma),
        Boolean.TRUE.equals(positiveIsSpending));
  }

  public static char separatorChar(String separator) {
    if (separator == null
        || separator.length() != 1
        || BankStatementParser.SEPARATORS.indexOf(separator.charAt(0)) < 0) {
      throw new InvalidInputException("Separator must be a comma, a semicolon or a tab!");
    }
    return separator.charAt(0);
  }
}
