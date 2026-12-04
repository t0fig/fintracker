import { describe, expect, it } from "vitest";
import {
  accountOf,
  continuePath,
  isMovedPath,
  movedPath,
  sectionOf,
  switchedPath
} from "#lib/utils/accountPaths.ts";

describe("sectionOf", () => {
  it("reads the section of an account page", () => {
    expect(sectionOf("/a/5/transactions")).toBe("transactions");
    expect(sectionOf("/a/5/recurring/modify/3")).toBe("recurring");
    expect(sectionOf("/a/5/settings?saved=added")).toBe("settings");
    expect(sectionOf("/a/5/budgets?month=2026-11")).toBe("budgets");
  });

  it("has none for Home, other pages or a lookalike segment", () => {
    expect(sectionOf("/a/5")).toBeUndefined();
    expect(sectionOf("/accounts/5")).toBeUndefined();
    expect(sectionOf("/transactions")).toBeUndefined();
    expect(sectionOf("/a/5/transactionsx")).toBeUndefined();
  });
});

describe("continuePath", () => {
  it("stays on the page after a save in the same account", () => {
    expect(continuePath("/a/5/transactions", "/a/5/transactions?saved=added")).toBe(
      "/a/5/transactions"
    );
    expect(continuePath("/a/5/settings", "/a/5/settings?saved=account-modified")).toBe(
      "/a/5/settings"
    );
  });

  it("follows a new account into the same section", () => {
    expect(continuePath("/a/5/transactions", "/a/7?saved=account-added")).toBe("/a/7/transactions");
  });

  it("leaves a deleted account through Home", () => {
    expect(continuePath("/a/5/settings", "/?saved=account-deleted")).toBe("/");
  });
});

describe("accountOf", () => {
  it("reads the account of an account page only", () => {
    expect(accountOf("/a/5/transactions?month=all")).toBe(5);
    expect(accountOf("/a/57")).toBe(57);
    expect(accountOf("/accounts/5")).toBeUndefined();
  });
});

describe("movedPath", () => {
  it("sends the old tags and categories pages to their part of Settings", () => {
    expect(movedPath("/tags", "", 5)).toBe("/a/5/settings#tags");
    expect(movedPath("/settings/tags", "", 5)).toBe("/a/5/settings#tags");
    expect(movedPath("/settings/categories", "", 5)).toBe("/a/5/settings#categories");
  });

  it("sends the old accounts settings to the account page", () => {
    expect(movedPath("/settings/accounts", "", 5)).toBe("/accounts/5");
  });

  it("renames repetitions to recurring and keeps the rest and the query", () => {
    expect(movedPath("/repetitions", "", 5)).toBe("/a/5/recurring");
    expect(movedPath("/repetitions/modify/3", "?x=1", 5)).toBe("/a/5/recurring/modify/3?x=1");
  });

  it("puts a section page under the account with its query", () => {
    expect(movedPath("/transactions", "?month=all", 5)).toBe("/a/5/transactions?month=all");
    expect(movedPath("/import", "", 5)).toBe("/a/5/import");
    expect(movedPath("/settings", "", 5)).toBe("/a/5/settings");
    expect(movedPath("/recurring/add", "", 5)).toBe("/a/5/recurring/add");
  });

  it("has none for current pages, unknown pages or a lookalike segment", () => {
    for (const path of [
      "/",
      "/a/5/transactions",
      "/accounts",
      "/tags/x",
      "/transactionsx",
      "/repetitionsx",
      "/constructor"
    ]) {
      expect(movedPath(path, "", 5)).toBeUndefined();
      expect(isMovedPath(path)).toBe(false);
    }
    expect(isMovedPath("/tags")).toBe(true);
  });
});

describe("switchedPath", () => {
  it("keeps the section and drops ids and filters of the old account", () => {
    expect(switchedPath("/a/5/transactions?category_id=9", 7)).toBe("/a/7/transactions");
    expect(switchedPath("/a/5/recurring/modify/3", 7)).toBe("/a/7/recurring");
  });

  it("opens Home from Home, other pages or nothing", () => {
    expect(switchedPath("/a/5", 7)).toBe("/a/7");
    expect(switchedPath("/accounts/5?from=%2Fa%2F5", 7)).toBe("/a/7");
    expect(switchedPath(undefined, 7)).toBe("/a/7");
  });
});
