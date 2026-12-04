import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import {
  categoryShares,
  chartScale,
  compareToLastMonth,
  fromFirstActive,
  sameDayLastMonth,
  sharePercent
} from "#lib/utils/dashboard.ts";

const month = (income: number, spending: number) => ({ month: "2026-11", income, spending });

describe("chartScale", () => {
  it("scales to the largest month when no month dwarfs the rest", () => {
    expect(chartScale([month(100, 50), month(300, 280)])).toEqual({ peak: 300, capped: false });
  });

  it("stops at one and a half times the next month when one is more than three times it", () => {
    expect(chartScale([month(100, 50), month(1_200_000, 90), month(0, 200)])).toEqual({
      peak: 300,
      capped: true
    });
  });

  it("never scales to zero", () => {
    expect(chartScale([month(0, 0)])).toEqual({ peak: 1, capped: false });
    expect(chartScale([month(500, 0)])).toEqual({ peak: 500, capped: false });
  });
});

const category = (id: number, name: string): Category => ({
  id,
  name,
  group: "G",
  kind: "expense",
  color: "slate",
  icon: "x",
  position: id,
  monthly_limit: null
});

describe("categoryShares", () => {
  const categories = [1, 2, 3, 4, 5, 6, 7].map((id) => category(id, `C${id}`));

  it("names each line, links it to its filter and keeps Uncategorised", () => {
    expect(
      categoryShares(
        [
          { category_id: 1, amount: 75 },
          { category_id: null, amount: 25 }
        ],
        categories
      ).map((line) => [line.name, line.filter, line.share])
    ).toEqual([
      ["C1", "1", 0.75],
      ["Uncategorized", "none", 0.25]
    ]);
  });

  it("folds the smallest into Everything else past the limit", () => {
    const totals = [10, 20, 30, 40, 50, 60, 70].map((amount, index) => ({
      category_id: index + 1,
      amount
    }));

    const lines = categoryShares(totals, categories, 6);

    expect(lines.map((line) => line.name)).toEqual([
      "C7",
      "C6",
      "C5",
      "C4",
      "C3",
      "Everything else"
    ]);
    expect(lines.at(-1)?.amount).toBe(30);
    expect(lines.at(-1)?.filter).toBeUndefined();
    expect(lines.reduce((total, line) => total + line.share, 0)).toBeCloseTo(1);
  });

  it("gives nothing when nothing was spent", () => {
    expect(categoryShares([], categories)).toEqual([]);
  });
});

describe("compareToLastMonth", () => {
  const euro = (value: number) => `€${value.toFixed(2)}`;

  it("says how much more or less than by the same day, with the percentage", () => {
    expect(compareToLastMonth(1200, 1000, "October", euro)).toBe(
      "€200.00 more than this time in October (20%)"
    );
    expect(compareToLastMonth(750, 1000, "October", euro)).toBe(
      "€250.00 less than this time in October (25%)"
    );
  });

  it("handles an empty or equal last month", () => {
    expect(compareToLastMonth(50, 0, "October", euro)).toBe("Nothing by this time in October");
    expect(compareToLastMonth(0, 0, "October", euro)).toBe("Nothing yet");
    expect(compareToLastMonth(10, 10, "October", euro)).toBe("Same as this time in October");
  });
});

describe("sameDayLastMonth", () => {
  it("runs from the first of last month to the same day", () => {
    expect(sameDayLastMonth("2026-12-01")).toEqual({ start: "2026-11-01", end: "2026-11-01" });
    expect(sameDayLastMonth("2026-01-15")).toEqual({ start: "2025-12-01", end: "2025-12-15" });
  });

  it("stops at the end of a shorter month", () => {
    expect(sameDayLastMonth("2026-03-31")).toEqual({ start: "2026-02-01", end: "2026-02-28" });
  });
});

describe("sharePercent", () => {
  it("does not round a real share down to nothing", () => {
    expect(sharePercent(0.004)).toBe("<1%");
    expect(sharePercent(0)).toBe("0%");
    expect(sharePercent(0.256)).toBe("26%");
  });
});

describe("fromFirstActive", () => {
  const month = (name: string, income: number, spending: number) => ({
    month: name,
    income,
    spending
  });
  const year = ["06", "07", "08", "09", "10", "11"].map((m) => `2026-${m}`);

  it("starts at the first month with money, showing at least three", () => {
    const months = year.map((m, i) => month(m, i >= 3 ? 10 : 0, 0));
    expect(fromFirstActive(months).map((m) => m.month)).toEqual(["2026-09", "2026-10", "2026-11"]);
    const lateStart = year.map((m, i) => month(m, 0, i === 5 ? 5 : 0));
    expect(fromFirstActive(lateStart).map((m) => m.month)).toEqual([
      "2026-09",
      "2026-10",
      "2026-11"
    ]);
    const early = year.map((m, i) => month(m, 0, i === 1 ? 5 : 0));
    expect(fromFirstActive(early)).toHaveLength(5);
  });

  it("keeps every month when there is no money at all", () => {
    expect(fromFirstActive(year.map((m) => month(m, 0, 0)))).toHaveLength(6);
  });
});
