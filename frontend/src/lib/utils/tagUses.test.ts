import { describe, expect, it } from "vitest";
import { tagDeleteQuestion, tagUses, tagUsesLabel } from "#lib/utils/tagUses.ts";

const tag = (transaction_count: number | null, recurring_count: number | null) => ({
  name: "food",
  transaction_count,
  recurring_count
});

describe("tagUsesLabel", () => {
  it("shows the transactions, singular for one", () => {
    expect(tagUsesLabel(tag(12, 0))).toBe("12 transactions");
    expect(tagUsesLabel(tag(1, 0))).toBe("1 transaction");
    expect(tagUsesLabel(tag(0, 0))).toBe("0 transactions");
  });

  it("adds the recurring items only when there are some", () => {
    expect(tagUsesLabel(tag(12, 1))).toBe("12 transactions, 1 recurring");
    expect(tagUsesLabel(tag(1, 2))).toBe("1 transaction, 2 recurring");
    expect(tagUsesLabel(tag(0, 1))).toBe("0 transactions, 1 recurring");
  });

  it("reads missing counts as none", () => {
    expect(tagUsesLabel(tag(null, null))).toBe("0 transactions");
  });
});

describe("tagUses", () => {
  it("names only what uses the tag", () => {
    expect(tagUses(tag(3, 0))).toBe("3 transactions");
    expect(tagUses(tag(0, 1))).toBe("1 recurring");
    expect(tagUses(tag(1, 1))).toBe("1 transaction and 1 recurring");
  });
});

describe("tagDeleteQuestion", () => {
  it("asks to delete an unused tag", () => {
    expect(tagDeleteQuestion(tag(0, 0))).toBe("Delete food?");
    expect(tagDeleteQuestion(tag(null, null))).toBe("Delete food?");
  });

  it("names the transactions it is removed from", () => {
    expect(tagDeleteQuestion(tag(12, 0))).toBe("Remove food from 12 transactions?");
    expect(tagDeleteQuestion(tag(1, 0))).toBe("Remove food from 1 transaction?");
  });

  it("names the recurring items it is removed from", () => {
    expect(tagDeleteQuestion(tag(0, 1))).toBe("Remove food from 1 recurring?");
  });

  it("names both when both use it", () => {
    expect(tagDeleteQuestion(tag(12, 2))).toBe("Remove food from 12 transactions and 2 recurring?");
  });
});
