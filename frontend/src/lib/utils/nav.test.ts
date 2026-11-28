import { describe, expect, it } from "vitest";
import { navCurrent } from "#lib/utils/nav.ts";

describe("navCurrent", () => {
  it("marks the page itself and its sub-pages", () => {
    expect(navCurrent("/transactions", "/transactions")).toBe("page");
    expect(navCurrent("/transactions/add", "/transactions")).toBe("true");
    expect(navCurrent("/settings/tags", "/settings")).toBe("true");
  });

  it("does not mark home for every page or a prefix that is not a segment", () => {
    expect(navCurrent("/transactions", "/")).toBeUndefined();
    expect(navCurrent("/tagsx", "/tags")).toBeUndefined();
  });
});
