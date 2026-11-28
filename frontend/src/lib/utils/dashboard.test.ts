import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import { categoryShares, compareToLastMonth } from "#lib/utils/dashboard.ts";

const category = (id: number, name: string): Category => ({
  id,
  name,
  group: "G",
  kind: "expense",
  color: "slate",
  icon: "x",
  position: id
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
      ["Uncategorised", "none", 0.25]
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

  it("says how much more or less, with the percentage", () => {
    expect(compareToLastMonth(1200, 1000, "October", euro)).toBe("€200.00 more than October (20%)");
    expect(compareToLastMonth(750, 1000, "October", euro)).toBe("€250.00 less than October (25%)");
  });

  it("handles an empty or equal last month", () => {
    expect(compareToLastMonth(50, 0, "October", euro)).toBe("Nothing in October");
    expect(compareToLastMonth(0, 0, "October", euro)).toBe("Nothing yet");
    expect(compareToLastMonth(10, 10, "October", euro)).toBe("Same as October");
  });
});
