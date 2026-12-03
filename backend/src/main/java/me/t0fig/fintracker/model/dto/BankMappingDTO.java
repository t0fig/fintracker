package me.t0fig.fintracker.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import me.t0fig.fintracker.exception.InvalidInputException;
import me.t0fig.fintracker.model.BankDateFormat;
import me.t0fig.fintracker.model.BankMapping;
import me.t0fig.fintracker.service.BankStatementParser;

public record BankMappingDTO(
    @Schema(allowableValues = {",", ";", "\t"}) String separator,
    @JsonProperty("header_row")
        @Schema(types = {"integer", "null"})
        @Min(value = 1, message = "The header line must be 1 or more!")
        Integer headerRow,
    @JsonProperty("date_column") @Schema(types = {"string", "null"}) String dateColumn,
    @JsonProperty("date_format") BankDateFormat dateFormat,
    @JsonProperty("payee_column") @Schema(types = {"string", "null"}) String payeeColumn,
    @JsonProperty("memo_column") @Schema(types = {"string", "null"}) String memoColumn,
    @JsonProperty("amount_column") @Schema(types = {"string", "null"}) String amountColumn,
    @JsonProperty("debit_column") @Schema(types = {"string", "null"}) String debitColumn,
    @JsonProperty("credit_column") @Schema(types = {"string", "null"}) String creditColumn,
    @JsonProperty("sign_column") @Schema(types = {"string", "null"}) String signColumn,
    @JsonProperty("spending_values")
        @Size(max = 10, message = "Enter at most 10 values that mean spending!")
        List<
                @Size(
                    max = 40,
                    message = "A value that means spending must be at most 40 characters!")
                String>
            spendingValues,
    @JsonProperty("decimal_comma") Boolean decimalComma,
    @JsonProperty("positive_is_spending") Boolean positiveIsSpending) {

  public static BankMappingDTO of(BankMapping mapping) {
    return new BankMappingDTO(
        String.valueOf(mapping.separator()),
        mapping.headerRow(),
        mapping.dateColumn(),
        mapping.dateFormat(),
        mapping.payeeColumn(),
        mapping.memoColumn(),
        mapping.amountColumn(),
        mapping.debitColumn(),
        mapping.creditColumn(),
        mapping.signColumn(),
        mapping.spendingValues(),
        mapping.decimalComma(),
        mapping.positiveIsSpending());
  }

  public BankMapping toMapping() {
    return new BankMapping(
        separatorChar(separator),
        headerRow,
        dateColumn,
        dateFormat,
        payeeColumn,
        memoColumn,
        amountColumn,
        debitColumn,
        creditColumn,
        signColumn,
        spendingValues == null ? List.of() : List.copyOf(spendingValues),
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
