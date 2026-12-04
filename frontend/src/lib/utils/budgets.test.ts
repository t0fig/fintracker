import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import {
  budgetFill,
  budgetLabel,
  budgetLines,
  budgetState,
  budgetTotal,
  withoutLimit
} from "#lib/utils/budgets.ts";

const money = (value: number) => `$${value.toFixed(2)}`;

const category = (id: number, kind: Category["kind"], monthly_limit: number | null): Category => ({
  id,
  name: `C${id}`,
  group: "G",
  kind,
  color: "slate",
  icon: "x",
  position: id,
  monthly_limit
});

describe("budgetState", () => {
  it("is on track under 80 %, close from 80 % to the limit and over past it", () => {
    expect(budgetState(79.99, 100)).toBe("under");
    expect(budgetState(80, 100)).toBe("near");
    expect(budgetState(100, 100)).toBe("near");
    expect(budgetState(100.01, 100)).toBe("over");
  });
});

describe("budgetLabel", () => {
  it("says what is left, or how far over", () => {
    expect(budgetLabel(280, 400, money)).toBe("$120.00 left");
    expect(budgetLabel(420, 400, money)).toBe("$20.00 over");
    expect(budgetLabel(400, 400, money)).toBe("$0.00 left");
  });
});

describe("budgetFill", () => {
  it("fills the bar to spent over limit, at most full", () => {
    expect(budgetFill(50, 200)).toBe(0.25);
    expect(budgetFill(300, 200)).toBe(1);
  });
});

describe("budgetLines", () => {
  const categories = [
    category(1, "expense", 400),
    category(2, "expense", null),
    category(3, "income", null),
    category(4, "expense", 50)
  ];
  const spending = [
    { category_id: 1, amount: 420 },
    { category_id: 2, amount: 10 },
    { category_id: null, amount: 7 }
  ];

  it("lists the limited spending categories in order with what they spent", () => {
    expect(
      budgetLines(categories, spending).map((line) => [line.category.id, line.spent, line.state])
    ).toEqual([
      [1, 420, "over"],
      [4, 0, "under"]
    ]);
  });

  it("totals the limits against what those categories spent", () => {
    expect(budgetTotal(budgetLines(categories, spending))).toEqual({ limit: 450, spent: 420 });
  });

  it("lists the spending categories without a limit", () => {
    expect(withoutLimit(categories).map((c) => c.id)).toEqual([2]);
  });
});
