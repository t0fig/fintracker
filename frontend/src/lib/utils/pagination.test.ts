import { describe, expect, it } from "vitest";
import { pageCount, clampPage, pageSlice } from "#lib/utils/pagination.ts";

describe("pageCount", () => {
  it("rounds up", () => {
    expect(pageCount(11, 5)).toBe(3);
  });

  it("is one for an empty list", () => {
    expect(pageCount(0, 5)).toBe(1);
  });
});

describe("clampPage", () => {
  it("moves back to the last page when the list shrinks", () => {
    expect(clampPage(4, 6, 5)).toBe(1);
  });

  it("never goes below the first page", () => {
    expect(clampPage(-1, 6, 5)).toBe(0);
  });
});

describe("pageSlice", () => {
  it("returns the items of one page", () => {
    expect(pageSlice([1, 2, 3, 4, 5, 6, 7], 1, 3)).toEqual([4, 5, 6]);
  });

  it("returns a short last page", () => {
    expect(pageSlice([1, 2, 3, 4], 1, 3)).toEqual([4]);
  });

  it("shows the last page when the page is past the end, as after a delete", () => {
    expect(pageSlice([1, 2, 3, 4], 5, 3)).toEqual([4]);
  });
});
