import { describe, expect, it } from "vitest";
import { buildRepetition, buildTransaction, validateRepetitionForm } from "./builders";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

const parsed = { name: "rent", amount: 800, frequencyValue: 1 };

describe("buildTransaction", () => {
  it("assembles the wire shape", () => {
    expect(
      buildTransaction(
        form([
          ["date", "2026-03-09"],
          ["category", "0"],
          ["tags", "food"],
          ["tags", "work"],
          ["description", "morning"]
        ]),
        { name: "coffee", amount: 4.5 }
      )
    ).toEqual({
      name: "coffee",
      amount: 4.5,
      date: "09.03.2026",
      category: 0,
      tags: ["food", "work"],
      description: "morning"
    });
  });

  it("defaults the category to expense", () => {
    expect(buildTransaction(form([]), { name: "x", amount: 1 }).category).toBe(1);
  });

  it("leaves optional fields undefined rather than empty", () => {
    const transaction = buildTransaction(form([]), { name: "x", amount: 1 });

    expect(transaction.date).toBeUndefined();
    expect(transaction.description).toBeUndefined();
    expect(transaction.tags).toEqual([]);
  });
});

describe("validateRepetitionForm", () => {
  const valid = form([["startDate", "2026-03-01"]]);

  it("accepts a complete form", () => {
    expect(validateRepetitionForm(valid, parsed)).toBeUndefined();
  });

  it("requires a count when ending after a count", () => {
    expect(
      validateRepetitionForm(
        form([
          ["endingType", "count"],
          ["startDate", "2026-03-01"]
        ]),
        parsed
      )
    ).toEqual({
      message: "With selected ending condition type you should provide a count!",
      field: "endingCount"
    });
  });

  it("requires a starting date", () => {
    expect(validateRepetitionForm(form([]), parsed)?.field).toBe("startDate");
  });

  it("reports the count before the starting date", () => {
    expect(validateRepetitionForm(form([["endingType", "count"]]), parsed)?.field).toBe(
      "endingCount"
    );
  });

  // test.fails: correct behaviour, expected to fail while the row stands.
  it.fails("requires an end date when ending on a date, known-issues S3: unchecked", () => {
    expect(
      validateRepetitionForm(
        form([
          ["endingType", "date"],
          ["startDate", "2026-03-01"]
        ]),
        parsed
      )?.field
    ).toBe("endingDate");
  });
});

describe("buildRepetition", () => {
  it("assembles the nested wire shape", () => {
    const repetition = buildRepetition(
      form([
        ["startDate", "2026-03-01"],
        ["endingType", "count"],
        ["frequencyType", "monthly"],
        ["category", "1"]
      ]),
      { ...parsed, endingCount: 3 }
    );

    expect(repetition).toEqual({
      start_date: "01.03.2026",
      ending_condition: { ending_type: "count", ending_date: undefined, count: 3 },
      transaction: { name: "rent", amount: 800, category: 1, tags: [], description: undefined },
      frequency: { type: "monthly", value: 1 }
    });
  });

  it("gives the template transaction no date", () => {
    expect(
      buildRepetition(form([["startDate", "2026-03-01"]]), parsed).transaction
    ).not.toHaveProperty("date");
  });
});
