import { describe, expect, it } from "vitest";
import { navCurrent } from "#lib/utils/nav.ts";

describe("navCurrent", () => {
  it("marks the page itself and its sub-pages", () => {
    expect(navCurrent("/a/5/transactions", "/a/5/transactions")).toBe("page");
    expect(navCurrent("/a/5/transactions/add", "/a/5/transactions")).toBe("true");
    expect(navCurrent("/a/5/settings/categories/3", "/a/5/settings")).toBe("true");
    expect(navCurrent("/a/5", "/a/5")).toBe("page");
  });

  it("does not mark home for every page or a prefix that is not a segment", () => {
    expect(navCurrent("/a/5/transactions", "/a/5")).toBeUndefined();
    expect(navCurrent("/a/5/transactions", "/")).toBeUndefined();
    expect(navCurrent("/a/5/tagsx", "/a/5/tags")).toBeUndefined();
  });

  it("does not mark another account's pages", () => {
    expect(navCurrent("/a/57/transactions", "/a/5/transactions")).toBeUndefined();
  });

  it("reads the relative links the server renders", () => {
    expect(navCurrent("/a/5/transactions/modify/7", "../../transactions")).toBe("true");
    expect(navCurrent("/a/5/recurring", "./recurring")).toBe("page");
    expect(navCurrent("/a/5/transactions/add", "..")).toBeUndefined();
    expect(navCurrent("/a/5/transactions", "../5")).toBeUndefined();
    expect(navCurrent("/a/5", "./5")).toBe("page");
  });
});
