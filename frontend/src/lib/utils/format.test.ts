import { describe, expect, it } from "vitest";
import {
  formatCompact,
  formatDay,
  formatMoney,
  formatSigned,
  formatTimeLeft
} from "#lib/utils/format.ts";

describe("formatCompact", () => {
  it("shortens large amounts to one decimal", () => {
    expect(formatCompact(1_234_567, "USD")).toBe("$1.2M");
    expect(formatCompact(950, "EUR")).toBe("€950");
  });
});

describe("formatMoney", () => {
  it("formats in the account's currency with grouping and two decimals", () => {
    expect(formatMoney(1150, "USD")).toBe("$1,150.00");
    expect(formatMoney(3.8, "EUR")).toBe("€3.80");
    expect(formatMoney(1234.5, "SEK")).toBe("kr\u00a01,234.50");
  });

  it("signs an amount by its transaction type", () => {
    expect(formatMoney(3200, "USD", "income")).toBe("+$3,200.00");
    expect(formatMoney(29.9, "USD", "expense")).toBe("-$29.90");
  });

  it("signs a net value and leaves zero unsigned", () => {
    expect(formatSigned(9.7, "EUR")).toBe("+€9.70");
    expect(formatSigned(-3.8, "EUR")).toBe("-€3.80");
    expect(formatSigned(0, "EUR")).toBe("€0.00");
  });

  it("rounds half up to the currency's minor unit", () => {
    expect(formatMoney(0.005, "USD")).toBe("$0.01");
    expect(formatMoney(12, "JPY")).toBe("¥12");
  });
});

describe("formatDay", () => {
  const today = "2026-11-27";

  it("names today and yesterday", () => {
    expect(formatDay("2026-11-27", today)).toBe("Today");
    expect(formatDay("2026-11-26", today)).toBe("Yesterday");
  });

  it("shows weekday, month and day within the year", () => {
    expect(formatDay("2026-11-24", today)).toBe("Tue Nov 24");
    expect(formatDay("2026-01-01", today)).toBe("Thu Jan 1");
  });

  it("adds the year for another year", () => {
    expect(formatDay("2025-12-31", today)).toBe("Wed Dec 31, 2025");
  });

  it("does not shift a day across a daylight saving change", () => {
    expect(formatDay("2026-03-29", "2026-03-30")).toBe("Yesterday");
    expect(formatDay("2026-10-25", "2026-10-26")).toBe("Yesterday");
  });
});

describe("formatTimeLeft", () => {
  const now = 1_000_000;
  const minutes = (count: number) => now + count * 60_000;

  it("writes hours and minutes, rounding a started minute up", () => {
    expect(formatTimeLeft(minutes(120), now)).toBe("2 h");
    expect(formatTimeLeft(minutes(112) + 1, now)).toBe("1 h 53 min");
    expect(formatTimeLeft(minutes(45), now)).toBe("45 min");
  });

  it("never says less than a minute", () => {
    expect(formatTimeLeft(now + 5_000, now)).toBe("1 min");
    expect(formatTimeLeft(now - 5_000, now)).toBe("1 min");
  });
});
