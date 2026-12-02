import { describe, expect, it } from "vitest";
import { flashMessage, withParams } from "#lib/utils/flash.ts";
import { decodeUndo, encodeUndo } from "#lib/utils/undo.ts";

describe("flashMessage", () => {
  it("reads the key for the page it lands on", () => {
    expect(flashMessage("/a/5/transactions", "added")).toBe("Transaction added.");
    expect(flashMessage("/a/5/recurring", "added")).toBe("Recurring transaction added.");
    expect(flashMessage("/a/5/settings", "tag-merged")).toBe("Tags merged.");
  });

  it("knows the dialog keys on any page and nothing else", () => {
    expect(flashMessage("/a/5", "category-added")).toBe("Category added.");
    expect(flashMessage("/a/5", "added")).toBe("Transaction added.");
    expect(flashMessage("/a/5", "nonsense")).toBeUndefined();
    expect(flashMessage("/a/5", null)).toBeUndefined();
  });
});

describe("withParams", () => {
  const list = "/a/5/transactions";

  it("replaces the prompt parameters and keeps the rest", () => {
    expect(
      withParams(`${list}?month=all&saved=added&similar=3`, { saved: "categorised" }, list)
    ).toBe(`${list}?month=all&saved=categorised`);
  });

  it("only returns into the app", () => {
    expect(withParams("//evil.example/x", { saved: "added" }, list)).toBe(`${list}?saved=added`);
    expect(withParams("https://evil.example", {}, list)).toBe(list);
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
