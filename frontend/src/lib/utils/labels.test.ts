import { describe, expect, it } from "vitest";
import { endsLabel, repeatsLabel, signedAmount } from "#lib/utils/labels.ts";

describe("signedAmount", () => {
  it("signs income with a plus and expense with a minus", () => {
    expect(signedAmount("income", 500)).toBe("+500.00");
    expect(signedAmount("expense", 4.5)).toBe("-4.50");
  });
});

describe("repeatsLabel", () => {
  it("names a single unit without a count", () => {
    expect(repeatsLabel({ type: "monthly", value: 1 })).toBe("Every month");
  });

  it("counts several units", () => {
    expect(repeatsLabel({ type: "weekly", value: 2 })).toBe("Every 2 weeks");
  });
});

describe("endsLabel", () => {
  it("describes each end rule", () => {
    expect(endsLabel({ ending_type: "never" })).toBe("Never");
    expect(endsLabel({ ending_type: "count", count: 1 })).toBe("After 1 time");
    expect(endsLabel({ ending_type: "count", count: 3 })).toBe("After 3 times");
    expect(endsLabel({ ending_type: "date", ending_date: "2026-12-31" })).toBe("On 31.12.2026");
  });
});
