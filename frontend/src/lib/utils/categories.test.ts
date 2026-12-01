import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import {
  fitsType,
  groupCategories,
  inlineCategoryRequest,
  moveCategory
} from "#lib/utils/categories.ts";

const category = (
  id: number,
  name: string,
  group: string,
  position: number,
  kind: Category["kind"] = "expense"
): Category => ({ id, name, group, kind, color: "slate", icon: "x", position });

const salary = category(1, "Salary", "Income", 0, "income");
const rent = category(2, "Rent", "Housing", 1);
const groceries = category(3, "Groceries", "Food", 2);
const utilities = category(4, "Utilities", "Housing", 3);

describe("groupCategories", () => {
  it("keeps groups in the order of their first member", () => {
    expect(
      groupCategories([utilities, groceries, rent, salary]).map((group) => [
        group.name,
        group.categories.map((c) => c.name)
      ])
    ).toEqual([
      ["Income", ["Salary"]],
      ["Housing", ["Rent", "Utilities"]],
      ["Food", ["Groceries"]]
    ]);
  });

  it("keeps only the requested type, with transfer categories in both", () => {
    const transfers = category(5, "Transfers", "Other", 4, "transfer");

    expect(groupCategories([salary, rent, transfers], "income").map((group) => group.name)).toEqual(
      ["Income", "Other"]
    );
    expect(
      groupCategories([salary, rent, transfers], "expense").flatMap((group) =>
        group.categories.map((c) => c.name)
      )
    ).toEqual(["Rent", "Transfers"]);
  });
});

describe("moveCategory", () => {
  it("swaps with the neighbour in its group and renumbers what changed", () => {
    expect(
      moveCategory([salary, rent, groceries, utilities], 4, "up").map((u) => [
        u.id,
        u.request.position
      ])
    ).toEqual([
      [4, 1],
      [2, 2],
      [3, 3]
    ]);
  });

  it("does not move past either end of its group", () => {
    expect(moveCategory([salary, rent, utilities], 2, "up")).toEqual([]);
    expect(moveCategory([salary, rent, utilities], 4, "down")).toEqual([]);
    expect(moveCategory([salary, rent], 1, "down")).toEqual([]);
  });

  it("renumbers equal positions into a strict order", () => {
    const tied = [category(5, "A", "G", 7), category(6, "B", "G", 7)];

    expect(moveCategory(tied, 6, "up").map((u) => [u.id, u.request.position])).toEqual([
      [6, 0],
      [5, 1]
    ]);
  });
});

describe("inlineCategoryRequest", () => {
  const posted = (entries: Record<string, string>) => {
    const form = new FormData();
    for (const [key, value] of Object.entries(entries)) form.append(key, value);
    return form;
  };

  it("does nothing unless the new category option is chosen", () => {
    expect(
      inlineCategoryRequest(posted({ category_id: "4", new_category: "Pets" }))
    ).toBeUndefined();
  });

  it("builds a category of the transaction's type in Other", () => {
    expect(
      inlineCategoryRequest(posted({ category_id: "new", new_category: " Pets ", type: "income" }))
    ).toEqual({
      request: { name: "Pets", group: "Other", kind: "income", color: "slate", icon: "🏷️" }
    });
  });

  it("needs a name of at most 255 characters", () => {
    expect(inlineCategoryRequest(posted({ category_id: "new", new_category: "  " }))).toEqual({
      error: "Enter a name for the new category."
    });
    expect(
      inlineCategoryRequest(posted({ category_id: "new", new_category: "x".repeat(256) }))
    ).toEqual({ error: "Category names can be at most 255 characters." });
  });

  it("keeps fitsType for transfer categories", () => {
    expect(fitsType(category(9, "Transfers", "Other", 0, "transfer"), "income")).toBe(true);
  });
});
