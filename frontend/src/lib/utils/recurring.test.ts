import { describe, expect, it } from "vitest";
import type { Category, Repetition } from "#lib/api.ts";
import {
  byNextDate,
  monthlyTotals,
  nextMonthSameDay,
  scheduleSentence
} from "#lib/utils/recurring.ts";

let id = 0;
const repetition = (payee: string, next: string | null): Repetition => ({
  id: ++id,
  start_date: "2026-01-01",
  next_date: next,
  ended: next === null,
  frequency: { type: "monthly", value: 1 },
  ending_condition: { ending_type: "never", ending_date: null, count: null },
  transaction: {
    id: 0,
    payee,
    amount: 1,
    type: "expense",
    category_id: null,
    memo: "",
    tags: [],
    date: "2026-01-01"
  }
});

describe("byNextDate", () => {
  it("lists the soonest first and ended ones last, by payee", () => {
    const sections = byNextDate([
      repetition("Rent", "2026-12-01"),
      repetition("Old gym", null),
      repetition("Spotify", "2026-11-28"),
      repetition("Bike", null)
    ]);

    expect(sections.map((s) => [s.name, s.repetitions.map((r) => r.transaction.payee)])).toEqual([
      ["Upcoming", ["Spotify", "Rent"]],
      ["Ended", ["Bike", "Old gym"]]
    ]);
  });

  it("leaves out an empty section", () => {
    expect(byNextDate([repetition("Rent", "2026-12-01")]).map((s) => s.name)).toEqual(["Upcoming"]);
  });
});

describe("monthlyTotals", () => {
  const every = (
    payee: string,
    amount: number,
    type: "income" | "expense",
    frequency: Repetition["frequency"],
    categoryId: number | null = null,
    next: string | null = "2026-12-01"
  ): Repetition => {
    const r = repetition(payee, next);
    return {
      ...r,
      frequency,
      transaction: { ...r.transaction, amount, type, category_id: categoryId }
    };
  };
  const transfers: Category = {
    id: 9,
    name: "Transfers",
    group: "Other",
    kind: "transfer",
    color: "blue",
    icon: "x",
    position: 0
  };

  it("brings every frequency to a month and leaves out ended and transfer ones", () => {
    expect(
      monthlyTotals(
        [
          every("Salary", 3000, "income", { type: "monthly", value: 1 }),
          every("Gym", 30, "expense", { type: "monthly", value: 1 }),
          every("Insurance", 120, "expense", { type: "yearly", value: 1 }),
          every("Coffee", 3, "expense", { type: "weekly", value: 2 }),
          every("Savings", 500, "expense", { type: "monthly", value: 1 }, 9),
          every("Old", 99, "expense", { type: "monthly", value: 1 }, null, null)
        ],
        [transfers]
      )
    ).toEqual({ income: 3000, spending: 30 + 10 + 6.5 });
  });
});

describe("scheduleSentence", () => {
  const today = "2026-11-29";

  it("reads the schedule back in words", () => {
    expect(
      scheduleSentence(
        {
          start_date: "2026-12-01",
          frequency: { type: "monthly", value: 1 },
          ending_condition: { ending_type: "never" }
        },
        today
      )
    ).toBe("Every month, starting Tue Dec 1, with no end date.");
    expect(
      scheduleSentence(
        {
          start_date: today,
          frequency: { type: "weekly", value: 2 },
          ending_condition: { ending_type: "count", count: 3 }
        },
        today
      )
    ).toBe("Every 2 weeks, starting today, 3 times.");
  });

  it("is empty until the schedule is complete", () => {
    expect(scheduleSentence({ frequency: { type: "monthly" } }, today)).toBe("");
  });
});

describe("nextMonthSameDay", () => {
  it("keeps the day, or the month's last day when it is shorter", () => {
    expect(nextMonthSameDay("2026-11-14")).toBe("2026-12-14");
    expect(nextMonthSameDay("2026-01-31")).toBe("2026-02-28");
    expect(nextMonthSameDay("2026-12-05")).toBe("2027-01-05");
  });
});
