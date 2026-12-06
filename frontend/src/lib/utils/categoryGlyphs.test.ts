import { describe, expect, it } from "vitest";
import { CATEGORY_ICONS, DEFAULT_ICON } from "#lib/utils/categories.ts";
import { categoryGlyph } from "#lib/utils/categoryGlyphs.ts";

describe("categoryGlyph", () => {
  it("draws every icon the picker offers, and the default, as a line icon", () => {
    const missing = [...CATEGORY_ICONS, DEFAULT_ICON].filter((emoji) => !categoryGlyph(emoji));

    expect(missing).toEqual([]);
  });

  it("matches an emoji typed with or without the emoji presentation selector", () => {
    for (const bare of ["🍽", "❤", "✈", "🏷"]) {
      expect(categoryGlyph(bare), bare).toBeDefined();
      expect(categoryGlyph(bare), bare).toBe(categoryGlyph(`${bare}\uFE0F`));
    }
  });

  it("leaves any other emoji to be shown as typed", () => {
    expect(categoryGlyph("🦄")).toBeUndefined();
  });
});
