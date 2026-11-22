package me.t0fig.fintracker;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Test shorthand: amounts at the scale the entity stores, 2. */
public final class Money {

  private Money() {}

  public static BigDecimal money(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
  }

  public static BigDecimal money(String value) {
    return new BigDecimal(value).setScale(2, RoundingMode.HALF_UP);
  }
}
