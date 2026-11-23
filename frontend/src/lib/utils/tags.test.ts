import { describe, expect, it } from "vitest";
import { addTag } from "./tags";

describe("addTag", () => {
  it("appends a trimmed, lower-cased tag", () => {
    expect(addTag(["food"], "  Work ")).toEqual(["food", "work"]);
  });

  it("ignores an empty draft", () => {
    expect(addTag(["food"], "   ")).toEqual(["food"]);
  });

  it("ignores a duplicate", () => {
    expect(addTag(["food"], "FOOD")).toEqual(["food"]);
  });

  it("rejects an unknown tag when a list of allowed tags is given", () => {
    expect(addTag([], "travel", ["food", "work"])).toEqual([]);
    expect(addTag([], "work", ["food", "work"])).toEqual(["work"]);
  });

  it("does not modify the list it was given", () => {
    const tags = ["food"];

    addTag(tags, "work");

    expect(tags).toEqual(["food"]);
  });
});
