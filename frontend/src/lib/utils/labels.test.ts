import { describe, expect, it } from "vitest";
import { endsPhrase, repeatsLabel } from "#lib/utils/labels.ts";

describe("repeatsLabel", () => {
  it("names a single unit without a count", () => {
    expect(repeatsLabel({ type: "monthly", value: 1 })).toBe("Every month");
  });

  it("counts several units", () => {
    expect(repeatsLabel({ type: "weekly", value: 2 })).toBe("Every 2 weeks");
  });
});

describe("endsPhrase", () => {
  it("describes each end rule mid-sentence", () => {
    expect(endsPhrase({ ending_type: "never" })).toBe("");
    expect(endsPhrase({ ending_type: "count", count: 1 })).toBe("ends after 1 time");
    expect(endsPhrase({ ending_type: "count", count: 3 })).toBe("ends after 3 times");
    expect(endsPhrase({ ending_type: "date", ending_date: "2026-12-31" })).toBe(
      "ends Dec 31, 2026"
    );
  });
});
