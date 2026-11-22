import { describe, expect, it } from "vitest";
import { fromWireDate, toWireDate } from "./dates";

describe("toWireDate", () => {
  it("turns an input date into the wire format", () => {
    expect(toWireDate("2026-03-09")).toBe("09.03.2026");
  });

  it("passes undefined through, so call sites choose their own fallback", () => {
    expect(toWireDate(undefined)).toBeUndefined();
  });

  it("keeps an empty field empty", () => {
    expect(toWireDate("")).toBe("");
  });

  it("does not validate: anything without a hyphen comes back unchanged", () => {
    expect(toWireDate("garbage")).toBe("garbage");
  });
});

describe("fromWireDate", () => {
  it("turns a wire date into an input date", () => {
    expect(fromWireDate("09.03.2026")).toBe("2026-03-09");
  });

  it("passes undefined through", () => {
    expect(fromWireDate(undefined)).toBeUndefined();
  });

  it("round-trips with toWireDate", () => {
    for (const iso of ["2026-01-01", "2024-02-29", "1999-12-31"]) {
      expect(fromWireDate(toWireDate(iso))).toBe(iso);
    }
  });
});
