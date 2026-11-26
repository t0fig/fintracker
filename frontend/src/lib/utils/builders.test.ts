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
  ["name", "coffee"],
  ["amount", "4.5"],
  ["date", "2026-03-09"],
  ["category", "0"],
  ["tags", "food"],
  ["tags", "work"],
  ["description", ""]
]);

const repetitionPost = form([
  ["frequencyValue", "2"],
  ["frequencyType", "monthly"],
  ["startDate", "2026-03-01"],
  ["endingType", "count"],
  ["endingCount", "3"],
  ["name", "rent"],
  ["amount", "800"],
  ["category", "1"],
  ["description", "flat"]
]);

describe("buildTransaction", () => {
  it("assembles the wire shape from a parsed post", () => {
    expect(buildTransaction(transactionSchema.parse(transactionPost))).toEqual({
      name: "coffee",
      amount: 4.5,
      date: "2026-03-09",
      category: 0,
      tags: ["food", "work"],
      description: ""
    });
  });
});

describe("buildRepetition", () => {
  it("assembles the nested wire shape, with only the chosen end rule", () => {
    expect(buildRepetition(repetitionSchema.parse(repetitionPost))).toEqual({
      start_date: "2026-03-01",
      frequency: { type: "monthly", value: 2 },
      ending_condition: { ending_type: "count", ending_date: undefined, count: 3 },
      transaction: { name: "rent", amount: 800, category: 1, tags: [], description: "flat" }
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
      name: "coffee",
      amount: 4.5,
      date: "2026-03-09",
      category: 0,
      tags: ["food", "work"],
      description: undefined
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
      transaction: { name: "rent", amount: 800, category: 1, description: "flat" }
    });
  });

  it("drops a unit or end rule the form does not offer", () => {
    const draft = repetitionFromValues({ frequencyType: "hourly", endingType: "soon" });

    expect(draft.frequency?.type).toBeUndefined();
    expect(draft.ending_condition?.ending_type).toBeUndefined();
  });
});
