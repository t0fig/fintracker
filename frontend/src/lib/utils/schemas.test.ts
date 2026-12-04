import { describe, expect, it } from "vitest";
import {
  accountSchema,
  categoriseSchema,
  categorySchema,
  nameSchema,
  parseAmount,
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
    expect(issues(nameSchema.safeParse(form({ name: "" })))).toEqual([["name", "Enter a name."]]);
    expect(issues(nameSchema.safeParse(form({ name: "   " })))).toEqual([
      ["name", "Enter a name."]
    ]);
  });

  it("rejects a name over the API's 255 characters", () => {
    expect(issues(nameSchema.safeParse(form({ name: "x".repeat(256) })))).toEqual([
      ["name", "Name can be at most 255 characters."]
    ]);
    expect(nameSchema.safeParse(form({ name: "x".repeat(255) })).success).toBe(true);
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
      ["date", "Enter a date."]
    ]);
  });

  it("rejects a zero or negative amount", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, amount: "0" })))).toEqual([
      ["amount", "Amount must be more than 0."]
    ]);
    expect(transactionSchema.safeParse(form({ ...valid, amount: "-1" })).success).toBe(false);
  });

  it("rejects a type other than income or expense", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, type: "0" })))).toEqual([
      ["type", "Choose Spending or Income."]
    ]);
  });

  it("requires a payee", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, payee: " " })))).toEqual([
      ["payee", "Enter a name."]
    ]);
  });

  it("rejects a memo over 255 characters", () => {
    expect(issues(transactionSchema.safeParse(form({ ...valid, memo: "x".repeat(256) })))).toEqual([
      ["memo", "Note can be at most 255 characters."]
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
      ["frequencyValue", "Use 1 or more."]
    ]);
    expect(issues(repetitionSchema.safeParse(form({ ...valid, frequencyValue: "1.5" })))).toEqual([
      ["frequencyValue", "Use a whole number."]
    ]);
  });

  it("rejects an unknown unit", () => {
    expect(issues(repetitionSchema.safeParse(form({ ...valid, frequencyType: "hourly" })))).toEqual(
      [["frequencyType", "Choose days, weeks, months or years."]]
    );
  });

  it("requires a count when ending after a number of times", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "count", endingCount: "" })))
    ).toEqual([["endingCount", "Enter the number of times."]]);
  });

  it("rejects a zero count", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "count", endingCount: "0" })))
    ).toEqual([["endingCount", "Use 1 or more."]]);
  });

  it("requires an end date when ending on a date", () => {
    expect(
      issues(repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "" })))
    ).toEqual([["endingDate", "Enter an end date."]]);
  });

  it("rejects an end date before the starting date", () => {
    expect(
      issues(
        repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "2026-02-28" }))
      )
    ).toEqual([["endingDate", "The end date is before the starting date."]]);
    expect(
      repetitionSchema.safeParse(form({ ...valid, endingType: "date", endingDate: "2026-03-01" }))
        .success
    ).toBe(true);
  });

  it("requires a starting date", () => {
    expect(issues(repetitionSchema.safeParse(form({ ...valid, startDate: "" })))).toEqual([
      ["startDate", "Enter a starting date."]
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

  it("rejects a currency that is not a known code", () => {
    expect(issues(accountSchema.safeParse(form({ name: "TRIP", currency: "EURO" })))).toEqual([
      ["currency", "Choose a currency from the list."]
    ]);
    expect(accountSchema.safeParse(form({ name: "TRIP", currency: "XYZ" })).success).toBe(false);
  });
});

describe("categorySchema", () => {
  const valid = { name: "Pets", group: "Other", kind: "expense", color: "teal", icon: "🐾" };
  const parsed = { ...valid, monthly_limit: null };

  it("accepts a palette colour and an emoji", () => {
    expect(categorySchema.parse(form(valid))).toEqual(parsed);
  });

  it("reads a monthly limit for spending only, and blank as none", () => {
    expect(categorySchema.parse(form({ ...valid, monthly_limit: "400" })).monthly_limit).toBe(400);
    expect(categorySchema.parse(form({ ...valid, monthly_limit: " " })).monthly_limit).toBeNull();
    expect(
      categorySchema.parse(form({ ...valid, kind: "income", monthly_limit: "50" })).monthly_limit
    ).toBeNull();
    expect(issues(categorySchema.safeParse(form({ ...valid, monthly_limit: "lots" })))).toEqual([
      ["monthly_limit", "Enter an amount, like 12.50."]
    ]);
  });

  it("accepts the transfer kind and nothing else beyond income and expense", () => {
    expect(categorySchema.parse(form({ ...valid, kind: "transfer" })).kind).toBe("transfer");
    expect(issues(categorySchema.safeParse(form({ ...valid, kind: "savings" })))).toEqual([
      ["kind", "Choose what it counts as."]
    ]);
  });

  it("rejects a colour outside the palette", () => {
    expect(issues(categorySchema.safeParse(form({ ...valid, color: "gold" })))).toEqual([
      ["color", "Choose a color."]
    ]);
  });

  it("files a category without an icon or group under the defaults", () => {
    expect(categorySchema.parse(form({ ...valid, group: " ", icon: "" }))).toEqual({
      ...parsed,
      group: "Other",
      icon: "🏷️"
    });
  });
});

describe("parseAmount", () => {
  it("reads plain, dollar and US thousands formats", () => {
    expect(parseAmount("12.5")).toBe(12.5);
    expect(parseAmount("$ 1,234.50")).toBe(1234.5);
    expect(parseAmount(".99")).toBe(0.99);
  });

  it("refuses what it would have to guess or round", () => {
    expect(parseAmount("12,50")).toEqual({ error: "Use a point for cents, like 12.50." });
    expect(parseAmount("12.345")).toEqual({ error: "Use at most 2 decimal places." });
    expect(parseAmount("1e3")).toEqual({ error: "Enter an amount, like 12.50." });
    expect(parseAmount("1000000000")).toEqual({ error: "Amount must be under 1,000,000,000." });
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
      ["ids", "Choose at least one transaction."],
      ["category_id", "Choose a category."]
    ]);
  });
});
