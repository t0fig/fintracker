import { describe, expect, it } from "vitest";
import type { Payee } from "#lib/api.ts";
import { findPayee, payeeNames } from "#lib/utils/payees.ts";

const payees: Payee[] = [
  { payee: "REWE", type: "expense", category_id: 5 },
  { payee: "Employer", type: "income", category_id: 1 },
  { payee: "rewe", type: "income", category_id: null }
];

describe("findPayee", () => {
  it("matches the whole name in any case, newest first", () => {
    expect(findPayee(payees, " rewe ")).toEqual(payees[0]);
    expect(findPayee(payees, "Employer")?.type).toBe("income");
  });

  it("does not match part of a name or nothing", () => {
    expect(findPayee(payees, "rew")).toBeUndefined();
    expect(findPayee(payees, "  ")).toBeUndefined();
  });
});

describe("payeeNames", () => {
  it("lists each name once, as first seen", () => {
    expect(payeeNames(payees)).toEqual(["REWE", "Employer"]);
  });
});
