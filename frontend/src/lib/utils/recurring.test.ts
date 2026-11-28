import { describe, expect, it } from "vitest";
import type { Repetition } from "#lib/api.ts";
import { byNextDate } from "#lib/utils/recurring.ts";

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
