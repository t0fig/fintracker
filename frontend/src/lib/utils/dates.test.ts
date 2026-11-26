import { describe, expect, it } from "vitest";
import { formatDate } from "#lib/utils/dates.ts";

describe("formatDate", () => {
  it("shows an ISO date as dd.MM.yyyy", () => {
    expect(formatDate("2026-03-09")).toBe("09.03.2026");
  });

  it("shows an absent date as empty", () => {
    expect(formatDate(undefined)).toBe("");
    expect(formatDate("")).toBe("");
  });
});
