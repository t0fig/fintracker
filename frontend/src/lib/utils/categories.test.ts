import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import { groupCategories, moveCategory } from "#lib/utils/categories.ts";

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
