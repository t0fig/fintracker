import { describe, expect, it } from "vitest";
import { monthBounds, monthLabel, readPeriod, shiftMonth, todayIso } from "#lib/utils/period.ts";

const today = "2026-11-27";
const none = { month: "", start: "", end: "" };

describe("readPeriod", () => {
  it("defaults to the current month", () => {
    expect(readPeriod(none, today)).toEqual({
      kind: "month",
      month: "2026-11",
      start: "2026-11-01",
      end: "2026-11-30"
    });
  });

  it("reads a month, all time or custom bounds", () => {
    expect(readPeriod({ ...none, month: "2024-02" }, today)).toMatchObject({
      start: "2024-02-01",
      end: "2024-02-29"
    });
    expect(readPeriod({ ...none, month: "all" }, today)).toEqual({ kind: "all" });
    expect(readPeriod({ ...none, start: "2026-01-05" }, today)).toEqual({
      kind: "custom",
      start: "2026-01-05",
      end: ""
    });
  });

  it("prefers a valid month over custom bounds and ignores an invalid one", () => {
    expect(readPeriod({ month: "2026-03", start: "2026-01-01", end: "" }, today).kind).toBe(
      "month"
    );
    expect(readPeriod({ ...none, month: "2026-13" }, today)).toMatchObject({ month: "2026-11" });
  });
});

describe("month helpers", () => {
  it("steps across a year boundary", () => {
    expect(shiftMonth("2026-01", -1)).toBe("2025-12");
    expect(shiftMonth("2026-12", 1)).toBe("2027-01");
  });

  it("knows the last day of each month", () => {
    expect(monthBounds("2026-04").end).toBe("2026-04-30");
    expect(monthBounds("2025-02").end).toBe("2025-02-28");
  });

  it("names a month", () => {
    expect(monthLabel("2026-11")).toBe("November 2026");
  });
});

describe("todayIso", () => {
  const lateEvening = new Date("2026-11-30T23:30:00Z");

  it("is the date where the user is", () => {
    expect(todayIso("Europe/Berlin", lateEvening)).toBe("2026-12-01");
    expect(todayIso("America/New_York", lateEvening)).toBe("2026-11-30");
    expect(todayIso("UTC", lateEvening)).toBe("2026-11-30");
  });

  it("falls back to UTC for a zone it does not know", () => {
    expect(todayIso("Mars/Olympus", lateEvening)).toBe("2026-11-30");
  });
});
