import { describe, expect, it } from "vitest";
import type { Transaction } from "#lib/api.ts";
import { groupByDay } from "#lib/utils/ledger.ts";

let id = 0;
const row = (date: string, type: Transaction["type"], amount: number): Transaction => ({
  id: ++id,
  date,
  type,
  amount,
  payee: "p",
  memo: "",
  tags: [],
  category_id: null
});

describe("groupByDay", () => {
  it("keeps the newest-first order and nets each day in cents", () => {
    const days = groupByDay([
      row("2026-11-20", "expense", 0.1),
      row("2026-11-20", "expense", 0.2),
      row("2026-11-20", "income", 10),
      row("2026-11-18", "expense", 3.8)
    ]);

    expect(days.map((day) => [day.date, day.total, day.transactions.length])).toEqual([
      ["2026-11-20", 9.7, 3],
      ["2026-11-18", -3.8, 1]
    ]);
  });

  it("gives nothing for no transactions", () => {
    expect(groupByDay([])).toEqual([]);
  });
});
