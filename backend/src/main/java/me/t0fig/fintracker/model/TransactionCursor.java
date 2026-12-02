package me.t0fig.fintracker.model;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Base64;
import me.t0fig.fintracker.exception.InvalidInputException;

public record TransactionCursor(LocalDate date, Long id) {

  public static TransactionCursor after(Transaction transaction) {
    return new TransactionCursor(transaction.getDate(), transaction.getId());
  }

  public static TransactionCursor parse(String text) {
    try {
      String[] parts = new String(Base64.getUrlDecoder().decode(text), UTF_8).split(":", 2);
      return new TransactionCursor(LocalDate.parse(parts[0]), Long.valueOf(parts[1]));
    } catch (IllegalArgumentException | DateTimeException | IndexOutOfBoundsException e) {
      throw new InvalidInputException("Invalid cursor!", e);
    }
  }

  public String encode() {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString((date + ":" + id).getBytes(UTF_8));
  }
}
