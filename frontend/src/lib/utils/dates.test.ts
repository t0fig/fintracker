import { describe, expect, it } from "vitest";
import { formatDate } from "#lib/utils/dates.ts";

describe("formatDate", () => {
  it("shows an ISO date as month, day and year", () => {
    expect(formatDate("2026-03-09")).toBe("Mar 9, 2026");
  });

  it("shows an absent date as empty", () => {
    expect(formatDate(undefined)).toBe("");
    expect(formatDate("")).toBe("");
  });
});
