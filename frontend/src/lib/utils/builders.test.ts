import { describe, expect, it } from "vitest";
import {
  buildRepetition,
  buildTransaction,
  repetitionFromValues,
  transactionFromValues
} from "#lib/utils/builders.ts";
import { formValues } from "#lib/utils/actions.ts";
import { repetitionSchema, transactionSchema } from "#lib/utils/schemas.ts";

// What a browser posts: every field present, empty ones as "".
const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

const transactionPost = form([
  ["payee", "coffee"],
  ["amount", "4.5"],
  ["date", "2026-03-09"],
  ["type", "income"],
  ["category_id", ""],
  ["tags", "food"],
  ["tags", "work"],
  ["memo", ""]
]);

const repetitionPost = form([
  ["frequencyValue", "2"],
  ["frequencyType", "monthly"],
  ["startDate", "2026-03-01"],
  ["endingType", "count"],
  ["endingCount", "3"],
  ["payee", "rent"],
  ["amount", "800"],
  ["type", "expense"],
  ["category_id", "4"],
  ["memo", "flat"]
]);

describe("buildTransaction", () => {
  it("assembles the wire shape from a parsed post, uncategorised as null", () => {
    expect(buildTransaction(transactionSchema.parse(transactionPost))).toEqual({
      payee: "coffee",
      amount: 4.5,
      date: "2026-03-09",
      type: "income",
      category_id: null,
      tags: ["food", "work"],
      memo: ""
    });
  });
});

describe("buildRepetition", () => {
  it("assembles the nested wire shape, with only the chosen end rule", () => {
    expect(buildRepetition(repetitionSchema.parse(repetitionPost))).toEqual({
      start_date: "2026-03-01",
      frequency: { type: "monthly", value: 2 },
      ending_condition: { ending_type: "count", ending_date: undefined, count: 3 },
      transaction: {
        payee: "rent",
        amount: 800,
        type: "expense",
        category_id: 4,
        tags: [],
        memo: "flat"
      }
    });
  });

  it("gives the template transaction no date", () => {
    expect(buildRepetition(repetitionSchema.parse(repetitionPost)).transaction).not.toHaveProperty(
      "date"
    );
  });
});

describe("transactionFromValues", () => {
  it("refills the fields as the user typed them", () => {
    expect(transactionFromValues(formValues(transactionPost))).toEqual({
      payee: "coffee",
      amount: 4.5,
      date: "2026-03-09",
      type: "income",
      category_id: null,
      tags: ["food", "work"],
      memo: undefined
    });
  });

  it("leaves an unparseable amount empty instead of zero", () => {
    expect(transactionFromValues({ amount: "abc" }).amount).toBeUndefined();
    expect(transactionFromValues({ amount: "" }).amount).toBeUndefined();
  });

  it("keeps a single tag as a list", () => {
    expect(transactionFromValues({ tags: "food" }).tags).toEqual(["food"]);
  });
});

describe("repetitionFromValues", () => {
  it("refills the fields as the user typed them", () => {
    expect(repetitionFromValues(formValues(repetitionPost))).toMatchObject({
      start_date: "2026-03-01",
      frequency: { type: "monthly", value: 2 },
      ending_condition: { ending_type: "count", count: 3 },
      transaction: { payee: "rent", amount: 800, type: "expense", category_id: 4, memo: "flat" }
    });
  });

  it("drops a unit or end rule the form does not offer", () => {
    const draft = repetitionFromValues({ frequencyType: "hourly", endingType: "soon" });

    expect(draft.frequency?.type).toBeUndefined();
    expect(draft.ending_condition?.ending_type).toBeUndefined();
  });
});
