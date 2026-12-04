import { describe, expect, it } from "vitest";
import type { Category } from "#lib/api.ts";
import { readFilter } from "#lib/utils/filters.ts";
import { groupByDay } from "#lib/utils/ledger.ts";
import { readPeriod } from "#lib/utils/period.ts";
import {
  actionQuery,
  amountFilterLabel,
  bulkCategoryGroups,
  bulkProblem,
  categoryFilterLabel,
  clearedFilter,
  hasFilters,
  listHref,
  listQuery,
  noMatchesText,
  opensMonth,
  periodName,
  periodPresets,
  rowDetails,
  selectionLabel
} from "#lib/utils/transactionList.ts";

const today = "2026-11-27";
const filterOf = (search: string) => readFilter(new URLSearchParams(search));
const periodOf = (search: string) => readPeriod(filterOf(search), today);

const category = (id: number, name: string, kind: Category["kind"]): Category => ({
  id,
  name,
  group: kind,
  kind,
  color: "slate",
  icon: "x",
  position: id,
  monthly_limit: null
});
const groceries = category(1, "Groceries", "expense");
const salary = category(2, "Salary", "income");
const transfer = category(3, "Transfer", "transfer");

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("listQuery", () => {
  it("adds kept and extra keys after the filter, replacing a repeated one", () => {
    expect(
      listQuery(filterOf("q=rewe&type=income"), [
        ["select", "1"],
        ["limit", "100"],
        ["select", "1"]
      ])
    ).toBe("type=income&q=rewe&select=1&limit=100");
    expect(listQuery(filterOf(""))).toBe("");
  });

  it("links the list with the query, or without a bare question mark", () => {
    expect(listHref("7", "q=rewe&select=1")).toBe("/a/7/transactions?q=rewe&select=1");
    expect(listHref("7", "")).toBe("/a/7/transactions");
  });
});

describe("periodPresets", () => {
  it("links this month without a month key and marks the shown period", () => {
    const presets = periodPresets(
      periodOf("month=2026-10&q=x"),
      filterOf("month=2026-10&q=x"),
      "2026-11"
    );

    expect(
      presets.map((preset) => [preset.label, listQuery(preset.filter), preset.current])
    ).toEqual([
      ["This month", "q=x", false],
      ["Last month", "month=2026-10&q=x", true],
      ["All time", "month=all&q=x", false]
    ]);
  });

  it("drops a custom range from every preset", () => {
    const filter = filterOf("start=2026-01-01&end=2026-02-01");

    expect(
      periodPresets(periodOf("start=2026-01-01"), filter, "2026-11").map((p) => listQuery(p.filter))
    ).toEqual(["", "month=2026-10", "month=all"]);
  });
});

describe("period names", () => {
  it("names a month, all time and a custom range", () => {
    expect(periodName(periodOf("month=2026-10"))).toBe("October 2026");
    expect(periodName(periodOf("month=all"))).toBe("All time");
    expect(periodName(periodOf("start=2026-01-01"))).toBe("Custom range");
    expect(noMatchesText(periodOf(""))).toBe(
      "Nothing in November 2026 matches the search or filters."
    );
    expect(noMatchesText(periodOf("month=all"))).toBe("Nothing matches the search or filters.");
  });
});

describe("filter chip labels", () => {
  it("names one category, counts several and survives unknown ids", () => {
    const categories = [groceries, salary];

    expect(categoryFilterLabel(["1"], categories)).toBe("Groceries");
    expect(categoryFilterLabel(["none"], categories)).toBe("Uncategorized");
    expect(categoryFilterLabel(["99"], categories)).toBe("Unknown");
    expect(categoryFilterLabel(["1", "none"], categories)).toBe("2 selected");
    expect(categoryFilterLabel([], categories)).toBeUndefined();
  });

  it("describes an amount range from either end", () => {
    expect(amountFilterLabel("5", "20", "EUR")).toBe("€5.00 to €20.00");
    expect(amountFilterLabel("5", "", "EUR")).toBe("from €5.00");
    expect(amountFilterLabel("", "20", "EUR")).toBe("up to €20.00");
    expect(amountFilterLabel("", "", "EUR")).toBeUndefined();
  });
});

describe("clearedFilter and hasFilters", () => {
  it("clears search and filters but keeps the period", () => {
    const filter = filterOf("month=2026-10&q=a&min=1&max=2&type=income&category_id=1&tags=t");

    expect(hasFilters(filter)).toBe(true);
    expect(listQuery(clearedFilter(filter))).toBe("month=2026-10");
    expect(hasFilters(clearedFilter(filter))).toBe(false);
  });
});

describe("rowDetails", () => {
  it("joins category, note and tags, skipping what is missing", () => {
    expect(rowDetails(groceries, "weekly", ["food", "home"])).toBe(
      "Groceries · weekly · #food · #home"
    );
    expect(rowDetails(undefined, "", [])).toBe("");
  });
});

describe("opensMonth", () => {
  it("is true for the first day and the first day of each new month", () => {
    const row = (id: number, date: string) => ({
      id,
      date,
      payee: "p",
      memo: "",
      amount: 1,
      type: "expense" as const,
      category_id: null,
      tags: []
    });
    const days = groupByDay([row(1, "2026-11-20"), row(2, "2026-11-02"), row(3, "2026-10-30")]);

    expect(days.map((_, index) => opensMonth(days, index))).toEqual([true, false, true]);
  });
});

describe("actionQuery", () => {
  it("keeps the list query without the one-off notice keys", () => {
    const url = new URL("http://app/a/1/transactions?month=all&saved=added&on=x&select=1&undo=t");

    expect(actionQuery(url)).toBe("?month=all&select=1&");
    expect(actionQuery(new URL("http://app/a/1/transactions?saved=added"))).toBe("?");
  });
});

describe("bulk categorize", () => {
  it("offers categories that fit every selected type", () => {
    const names = (types: string[]) =>
      bulkCategoryGroups([groceries, salary, transfer], types).flatMap((group) =>
        group.categories.map((c) => c.name)
      );

    expect(names([])).toEqual(["Groceries", "Salary", "Transfer"]);
    expect(names(["income"])).toEqual(["Salary", "Transfer"]);
    expect(names(["expense", "income"])).toEqual(["Transfer"]);
  });

  it("asks for a row first, then a category", () => {
    expect(bulkProblem(form([["category_id", "1"]]))).toBe("Tick at least one transaction.");
    expect(bulkProblem(form([["ids", "4"]]))).toBe("Choose a category.");
    expect(
      bulkProblem(
        form([
          ["ids", "4"],
          ["category_id", "none"]
        ])
      )
    ).toBeUndefined();
  });

  it("counts against what is shown when not everything is", () => {
    expect(selectionLabel(3, 120, 50)).toBe("3 selected of 50 shown");
    expect(selectionLabel(3, 50, 50)).toBe("3 selected");
  });
});
