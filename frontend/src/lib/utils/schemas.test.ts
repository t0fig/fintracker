import { describe, expect, it } from "vitest";
import {
  addTransactionSchema,
  modifyTransactionSchema,
  nameSchema,
  renameAccountSchema,
  repetitionSchema
} from "./schemas";

const form = (entries: Record<string, string>) => {
  const data = new FormData();
  for (const [key, value] of Object.entries(entries)) data.append(key, value);
  return data;
};

const messages = (result: { success: boolean; error?: { issues: { message: string }[] } }) =>
  result.error?.issues.map((issue) => issue.message) ?? [];

describe("nameSchema", () => {
  it("accepts a name", () => {
    expect(nameSchema.safeParse(form({ name: "food" })).success).toBe(true);
  });

  it("rejects a missing name", () => {
    expect(messages(nameSchema.safeParse(form({})))).toEqual(["Name is required!"]);
  });
});

describe("renameAccountSchema", () => {
  it("parses the id as a number", () => {
    const result = renameAccountSchema.safeParse(form({ id: "3", name: "SAVINGS" }));

    expect(result.success && result.data.id).toBe(3);
  });

  it("rejects a zero id", () => {
    expect(messages(renameAccountSchema.safeParse(form({ id: "0", name: "X" })))).toEqual([
      "Id must be a positive integer!"
    ]);
  });
});

describe("transaction schemas", () => {
  it("parse the amount as a number", () => {
    const result = addTransactionSchema.safeParse(form({ name: "coffee", amount: "4.5" }));

    expect(result.success && result.data.amount).toBe(4.5);
  });

  it("keep their own required wording", () => {
    expect(messages(addTransactionSchema.safeParse(form({ name: "x" })))).toEqual([
      "Amount is required"
    ]);
    expect(messages(modifyTransactionSchema.safeParse(form({ name: "x" })))).toEqual([
      "Amount is required!"
    ]);
  });

  it("reject a negative amount", () => {
    expect(addTransactionSchema.safeParse(form({ name: "x", amount: "-1" })).success).toBe(false);
  });

  // test.fails: correct behaviour, expected to fail while the row stands.
  it.fails("reject a zero amount, known-issues S3: min(0) where the API requires > 0", () => {
    expect(addTransactionSchema.safeParse(form({ name: "x", amount: "0" })).success).toBe(false);
  });
});

describe("repetitionSchema", () => {
  const valid = { name: "rent", amount: "800", frequencyValue: "1" };

  it("accepts a repetition without an ending count", () => {
    const result = repetitionSchema.safeParse(form(valid));

    expect(result.success && result.data.endingCount).toBeUndefined();
  });

  it("rejects a zero frequency", () => {
    expect(messages(repetitionSchema.safeParse(form({ ...valid, frequencyValue: "0" })))).toEqual([
      "Frequency value must be a positive number!"
    ]);
  });

  it("rejects a zero ending count", () => {
    expect(messages(repetitionSchema.safeParse(form({ ...valid, endingCount: "0" })))).toEqual([
      "Ending count must be a positive number!"
    ]);
  });
});
