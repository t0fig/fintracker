import { describe, expect, it } from "vitest";
import {
  amountMode,
  carriedFields,
  checkSummary,
  columnValue,
  dateOptionLabel,
  decodeText,
  fileSizeError,
  firstDateCell,
  importLabel,
  lineLabel,
  mappingFromForm,
  parseBankDate,
  resultMessage,
  restoreMessage,
  rowSummary,
  skippedLine,
  uncategorisedCount,
  uncategorisedNote
} from "#lib/utils/bankImport.ts";

const form = (entries: [string, string][]) => {
  const data = new FormData();
  for (const [key, value] of entries) data.append(key, value);
  return data;
};

describe("decodeText", () => {
  it("reads UTF-8 and falls back to Windows-1252 for bytes that are not UTF-8", () => {
    expect(decodeText(new TextEncoder().encode("Café Lumière").buffer)).toBe("Café Lumière");
    expect(decodeText(new Uint8Array([0x43, 0x61, 0x66, 0xe9]).buffer)).toBe("Café");
  });
});

describe("mappingFromForm", () => {
  it("turns empty selections into no column and checkboxes into booleans", () => {
    expect(
      mappingFromForm(
        form([
          ["separator", ";"],
          ["date_column", "Date"],
          ["date_format", "d.M.uuuu"],
          ["payee_column", "Payee"],
          ["memo_column", ""],
          ["amount_column", "Amount"],
          ["debit_column", ""],
          ["credit_column", ""],
          ["decimal_comma", "true"]
        ])
      )
    ).toEqual({
      separator: ";",
      header_row: null,
      date_column: "Date",
      date_format: "d.M.uuuu",
      payee_column: "Payee",
      memo_column: null,
      amount_column: "Amount",
      debit_column: null,
      credit_column: null,
      sign_column: null,
      spending_values: [],
      decimal_comma: true,
      positive_is_spending: false
    });
  });

  it("drops a date format or separator the API does not offer", () => {
    const mapping = mappingFromForm(
      form([
        ["date_format", "yy"],
        ["separator", "|"]
      ])
    );

    expect(mapping.date_format).toBeUndefined();
    expect(mapping.separator).toBe(",");
  });

  it("reads the header line as a positive whole number", () => {
    expect(mappingFromForm(form([["header_row", "4"]])).header_row).toBe(4);
    expect(mappingFromForm(form([["header_row", ""]])).header_row).toBeNull();
    expect(mappingFromForm(form([["header_row", "0"]])).header_row).toBeNull();
    expect(mappingFromForm(form([["header_row", "2.5"]])).header_row).toBeNull();
  });
});

describe("lineLabel", () => {
  it("shows a raw line's cells without the empty ones", () => {
    expect(lineLabel({ number: 2, cells: ["Konto", "", "DE12 3456"] })).toBe("Konto · DE12 3456");
    expect(lineLabel({ number: 3, cells: [] })).toBe("(empty)");
  });
});

describe("resultMessage", () => {
  it("lists what happened, leaving out what did not", () => {
    expect(resultMessage({ imported: 1, categorised: 0, duplicates: 0, zero: 0 })).toBe(
      "Imported 1 transaction."
    );
    expect(resultMessage({ imported: 12, categorised: 5, duplicates: 2, zero: 1 })).toBe(
      "Imported 12 transactions, 5 categorized from your history, skipped 2 already in the account, skipped 1 zero amount."
    );
    expect(resultMessage({ imported: 3, skipped: 2 })).toBe(
      "Imported 3 transactions, skipped 2 rows that could not be read."
    );
  });
});

describe("date samples", () => {
  it("parses a cell the way the API does", () => {
    expect(parseBankDate("03.11.26", "d.M.uu")).toBe("2026-11-03");
    expect(parseBankDate("3.11.2026", "d.M.uuuu")).toBe("2026-11-03");
    expect(parseBankDate("11/3/2026", "M/d/uuuu")).toBe("2026-11-03");
    expect(parseBankDate("2026-1-3", "uuuu-M-d")).toBe("2026-01-03");
    expect(parseBankDate("31.02.2026", "d.M.uuuu")).toBeNull();
    expect(parseBankDate("03.11.2026", "d.M.uu")).toBeNull();
    expect(parseBankDate("03.11.26", "d.M.uuuu")).toBeNull();
  });

  it("labels each format with how it reads the sample, or with an example", () => {
    expect(dateOptionLabel("d.M.uu", "03.11.26")).toBe("03.11.26 -> Nov 3, 2026");
    expect(dateOptionLabel("M/d/uuuu", "03.11.26")).toBe("12/31/2026 (does not match)");
    expect(dateOptionLabel("d.M.uuuu", undefined)).toBe("31.12.2026");
  });

  it("samples the first cell of the date column that reads as a date", () => {
    const rows = [
      ["", "Opening"],
      ["31.02.2026", "Typo"],
      ["03.11.26", "Shop"]
    ];
    expect(firstDateCell(rows, 0)).toBe("03.11.26");
    expect(firstDateCell([["Total"]], 0)).toBe("Total");
    expect(firstDateCell(rows, -1)).toBeUndefined();
  });
});

describe("restoreMessage", () => {
  it("counts the restored rows", () => {
    expect(restoreMessage(1)).toBe("Restored 1 transaction.");
    expect(restoreMessage(560)).toBe("Restored 560 transactions.");
  });
});

describe("uncategorisedNote", () => {
  it("says all, some or none without the odd 'N of the N'", () => {
    expect(uncategorisedNote(60, 60)).toBe("None of the 60 new transactions has a category yet.");
    expect(uncategorisedNote(60, 16)).toBe("16 of the 60 new transactions have no category yet.");
    expect(uncategorisedNote(1, 1)).toBe("The new transaction has no category yet.");
    expect(uncategorisedNote(5, 0)).toBe("Everything new already has a category.");
  });
});

describe("amount mode", () => {
  const both = (mode: string) =>
    mappingFromForm(
      form([
        ["amount_mode", mode],
        ["amount_column", "Amount"],
        ["debit_column", "Out"],
        ["credit_column", "In"],
        ["sign_column", "D/C"],
        ["spending_values", "D, Debit ,,"]
      ])
    );

  it("keeps only the columns of the chosen mode", () => {
    expect(both("single")).toMatchObject({
      amount_column: "Amount",
      debit_column: null,
      credit_column: null,
      sign_column: null
    });
    expect(both("split")).toMatchObject({
      amount_column: null,
      debit_column: "Out",
      credit_column: "In",
      sign_column: null
    });
    expect(both("sign")).toMatchObject({
      amount_column: "Amount",
      debit_column: null,
      credit_column: null,
      sign_column: "D/C",
      spending_values: ["D", "Debit"]
    });
  });

  it("reads the mode back from a mapping", () => {
    expect(amountMode(both("split"))).toBe("split");
    expect(amountMode(both("single"))).toBe("single");
    expect(amountMode(both("sign"))).toBe("sign");
    expect(amountMode({})).toBe("single");
  });

  it("carries the spending values through a round trip", () => {
    const mapping = both("sign");
    const carried = form([["amount_mode", amountMode(mapping)], ...carriedFields(mapping)]);
    expect(mappingFromForm(carried)).toEqual(mapping);
  });
});

describe("checkSummary", () => {
  it("says what would happen, leaving out what would not", () => {
    expect(checkSummary({ imported: 5, duplicates: 1, zero: 0, categorised: 2, rows: [] })).toBe(
      "5 new transactions, 2 with a category from your history, 1 row is already in the account."
    );
    expect(checkSummary({ imported: 1, duplicates: 0, zero: 2, categorised: 0, rows: [] })).toBe(
      "1 new transaction, 2 rows have a zero amount."
    );
    expect(
      checkSummary({
        imported: 4,
        duplicates: 0,
        zero: 0,
        categorised: 0,
        rows: [],
        skipped: [{ line: 3, reason: "no name" }]
      })
    ).toBe("4 new transactions, 1 row is skipped.");
  });

  it("names a skipped row by its line in the file", () => {
    expect(skippedLine({ line: 14, reason: "31.02.2026 is not a date" })).toBe(
      "Line 14: 31.02.2026 is not a date"
    );
  });
});

describe("check step", () => {
  it("summarises a row with its date, category and status", () => {
    expect(rowSummary({ date: "2026-11-01", status: "duplicate" }, "Groceries")).toBe(
      "Nov 1, 2026 · Groceries · Already in the account"
    );
    expect(rowSummary({ date: "2026-11-02" }, undefined)).toBe(
      "Nov 2, 2026 · No category yet · New"
    );
  });

  it("labels the import button by count and while it runs", () => {
    expect(importLabel(1, false)).toBe("Import 1 transaction");
    expect(importLabel(12, false)).toBe("Import 12 transactions");
    expect(importLabel(12, true)).toBe("Importing...");
  });

  it("carries set columns and true flags only", () => {
    expect(
      carriedFields({
        separator: ";",
        date_column: "Date",
        memo_column: null,
        amount_column: "Amount",
        decimal_comma: true,
        positive_is_spending: false
      })
    ).toEqual([
      ["separator", ";"],
      ["date_column", "Date"],
      ["amount_column", "Amount"],
      ["decimal_comma", "true"]
    ]);
  });
});

describe("columns step", () => {
  it("selects None for a missing optional column and nothing for a required one", () => {
    expect(columnValue({ date_column: "Date" }, "date_column", false)).toBe("Date");
    expect(columnValue({ memo_column: null }, "memo_column", true)).toBe("");
    expect(columnValue({}, "payee_column", false)).toBeUndefined();
  });
});

describe("done step", () => {
  it("counts the new transactions left without a category", () => {
    expect(uncategorisedCount({ imported: 10, categorised: 4 })).toBe(6);
    expect(uncategorisedCount({})).toBe(0);
  });
});

describe("fileSizeError", () => {
  it("rejects files over 1 MB before they are sent", () => {
    expect(fileSizeError(1024 * 1024)).toBe("");
    expect(fileSizeError(1024 * 1024 + 1)).toBe("The file is larger than 1 MB.");
    expect(fileSizeError(undefined)).toBe("");
  });
});
