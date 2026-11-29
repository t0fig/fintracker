import { describe, expect, it } from "vitest";
import {
  accountSchema,
  categoriseSchema,
  categorySchema,
  nameSchema,
  renameAccountSchema,
  repetitionSchema,
  transactionSchema
} from "#lib/utils/schemas.ts";

// What a browser posts: every field present, empty ones as "".
const form = (entries: Record<string, string>) => {
  const data = new FormData();
  for (const [key, value] of Object.entries(entries)) data.append(key, value);
  return data;
};

const issues = (result: { error?: { issues: { message: string; path: PropertyKey[] }[] } }) =>
  result.error?.issues.map((issue) => [String(issue.path[0]), issue.message]) ?? [];

describe("nameSchema", () => {
  it("accepts a name and trims it", () => {
    const result = nameSchema.safeParse(form({ name: "  food " }));

    expect(result.success && result.data.name).toBe("food");
  });

  it("rejects an empty or blank name", () => {
    expect(issues(nameSchema.safeParse(form({ name: "" })))).toEqual([
      ["name", "Name is required!"]
    ]);
    expect(issues(nameSchema.safeParse(form({ name: "   " })))).toEqual([
      ["name", "Name is required!"]
    ]);
  });

  it("rejects a name over the API's 255 characters", () => {
    expect(issues(nameSchema.safeParse(form({ name: "x".repeat(256) })))).toEqual([
      ["name", "Name must be at most 255 characters!"]
    ]);
    expect(nameSchema.safeParse(form({ name: "x".repeat(255) })).success).toBe(true);
  });
});

describe("renameAccountSchema", () => {
  it("parses the id as a number", () => {
    const result = renameAccountSchema.safeParse(form({ id: "3", name: "SAVINGS" }));

    expect(result.success && result.data.id).toBe(3);
  });

  it("rejects a zero id", () => {
    expect(renameAccountSchema.safeParse(form({ id: "0", name: "X" })).success).toBe(false);
  });
});

describe("transactionSchema", () => {
  const valid = {
    payee: "coffee",
    amount: "4.5",
    date: "2026-03-09",
    type: "income",
    memo: ""
  };

  it("parses a browser post", () => {
    expect(transactionSchema.parse(form(valid))).toEqual({
      payee: "coffee",
      amount: 4.5,
      date: "2026-03-09",
      type: "income",
      tags: [],
      memo: ""
    });
  });

  it("requires a date instead of letting the API default it to today", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, date: "" })))).toEqual([
      ["date", "Date is required!"]
    ]);
  });

  it("rejects a zero or negative amount", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, amount: "0" })))).toEqual([
      ["amount", "Amount must be greater than 0!"]
    ]);
    expect(transactionSchema.safeParse(form({ ...valid, amount: "-1" })).success).toBe(false);
  });

  it("rejects a type other than income or expense", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, type: "0" })))).toEqual([
      ["type", "Please choose a type!"]
    ]);
  });

  it("requires a payee", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, payee: " " })))).toEqual([
      ["payee", "Payee is required!"]
    ]);
  });

  it("rejects a memo over 255 characters", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, memo: "x".repeat(256) })))).toEqual([
      ["memo", "Memo must be at most 255 characters!"]
    ]);
  });
});

describe("repetitionSchema", () => {
  const valid = {
    payee: "rent",
    amount: "800",
    type: "expense",
    memo: "",
    startDate: "2026-03-01",
    frequencyType: "monthly",
    frequencyValue: "1",
    endingType: "never"
  };

  it("accepts a repetition that never ends", () => {
    const result = repetitionSchema.safeParse(form(valid));

    expect(result.success && result.data.endingCount).toBeUndefined();
  });

  it("rejects a zero or fractional interval", () => {
    expect(issues(repetitionSchema.safeParse(form({ ...valid, frequencyValue: "0" })))).toEqual([
      ["frequencyValue", "Interval must be at least 1!"]
    ]);
    expect(issues(repetitionSchema.safeParse(form({ ...valid, frequencyValue: "1.5" })))).toEqual([
      ["frequencyValue", "Interval must be a whole number!"]
    ]);
  });

  it("rejects an unknown unit", () => {
    expect(issues(repetitionSchema.safeParse(form({ ...valid, frequencyType: "hourly" })))).toEqual(
      [["frequencyType", "Please choose a unit!"]]
    );
  });

  it("requires a count when ending after a number of times", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "count", endingCount: "" })))
    ).toEqual([["endingCount", "Count is required!"]]);
  });

  it("rejects a zero count", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "count", endingCount: "0" })))
    ).toEqual([["endingCount", "Count must be at least 1!"]]);
  });

  it("requires an end date when ending on a date", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "" })))
    ).toEqual([["endingDate", "End date is required!"]]);
  });

  it("rejects an end date before the starting date", () => {
    expect(
      issues(
        repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "2026-02-28" }))
      )
    ).toEqual([["endingDate", "End date must not be before the starting date!"]]);
    expect(
      repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "2026-03-01" }))
        .success
    ).toBe(true);
  });

  it("requires a starting date", () => {
    expect(issues(repetitionSchema.safeParse(form({ ...valid, startDate: "" })))).toEqual([
      ["startDate", "Starting date is required!"]
    ]);
  });
});

describe("accountSchema", () => {
  it("upper-cases a currency code and leaves an empty one unset", () => {
    const typed = accountSchema.safeParse(form({ name: "TRIP", currency: " sek " }));
    const empty = accountSchema.safeParse(form({ name: "TRIP", currency: "" }));

    expect(typed.success && typed.data.currency).toBe("SEK");
    expect(empty.success && empty.data.currency).toBeUndefined();
  });

  it("rejects a currency that is not three letters", () => {
    expect(issues(accountSchema.safeParse(form({ name: "TRIP", currency: "EURO" })))).toEqual([
      ["currency", "Currency must be a 3-letter code like USD!"]
    ]);
  });
});

describe("categorySchema", () => {
  const valid = { name: "Pets", group: "Other", kind: "expense", color: "teal", icon: "🐾" };

  it("accepts a palette colour and an emoji", () => {
    expect(categorySchema.parse(form(valid))).toEqual(valid);
  });

  it("accepts the transfer kind and nothing else beyond income and expense", () => {
    expect(categorySchema.parse(form({ ...valid, kind: "transfer" })).kind).toBe("transfer");
    expect(issues(categorySchema.safeParse(form({ ...valid, kind: "savings" })))).toEqual([
      ["kind", "Please choose a kind!"]
    ]);
  });

  it("rejects a colour outside the palette and an empty icon", () => {
    expect(issues(categorySchema.safeParse(form({ ...valid, color: "gold", icon: " " })))).toEqual([
      ["color", "Please choose a colour!"],
      ["icon", "Icon is required!"]
    ]);
  });
});

describe("categoriseSchema", () => {
  const posted = (ids: string[], category: string) => {
    const data = form({ category_id: category });
    for (const id of ids) data.append("ids", id);
    return data;
  };

  it("reads the ticked ids and a category, with none as uncategorised", () => {
    expect(categoriseSchema.parse(posted(["4", "9"], "7"))).toEqual({
      ids: [4, 9],
      category_id: 7
    });
    expect(categoriseSchema.parse(posted(["4"], "none")).category_id).toBeNull();
  });

  it("needs a row and a chosen category", () => {
    expect(issues(categoriseSchema.safeParse(posted([], "")))).toEqual([
      ["ids", "Choose at least one transaction!"],
      ["category_id", "Please choose a category!"]
    ]);
  });
});
