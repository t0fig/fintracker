import { describe, expect, it } from "vitest";
import { flashMessage, withParams } from "#lib/utils/flash.ts";
import { decodeUndo, encodeUndo } from "#lib/utils/undo.ts";

describe("flashMessage", () => {
  it("reads the key for the page it lands on", () => {
    expect(flashMessage("/transactions", "added")).toBe("Transaction added.");
    expect(flashMessage("/recurring", "added")).toBe("Recurring transaction added.");
    expect(flashMessage("/settings", "tag-merged")).toBe("Tags merged.");
  });

  it("knows the dialog keys on any page and nothing else", () => {
    expect(flashMessage("/", "category-added")).toBe("Category added.");
    expect(flashMessage("/", "nonsense")).toBeUndefined();
    expect(flashMessage("/", null)).toBeUndefined();
  });
});

describe("withParams", () => {
  it("replaces the prompt parameters and keeps the rest", () => {
    expect(
      withParams("/transactions?month=all&saved=added&similar=3", { saved: "categorised" })
    ).toBe("/transactions?month=all&saved=categorised");
  });

  it("only returns into the app", () => {
    expect(withParams("//evil.example/x", { saved: "added" })).toBe("/transactions?saved=added");
    expect(withParams("https://evil.example", {})).toBe("/transactions");
  });
});

describe("undo tokens", () => {
  const coffee = {
    payee: "Coffee",
    amount: 3.8,
    type: "expense" as const,
    date: "2026-11-25",
    category_id: 7,
    memo: "",
    tags: ["work"]
  };

  it("round-trip a deleted transaction", () => {
    expect(decodeUndo(encodeUndo(coffee))).toEqual(coffee);
  });

  it("reject anything that is not a transaction", () => {
    expect(decodeUndo(null)).toBeUndefined();
    expect(decodeUndo("not-base64-json")).toBeUndefined();
    const bad = Buffer.from(JSON.stringify({ ...coffee, type: "gift" })).toString("base64url");
    expect(decodeUndo(bad)).toBeUndefined();
  });
});
