import { describe, expect, it } from "vitest";
import { House, PiggyBank, Receipt, Repeat, Settings } from "@lucide/svelte";
import { mainNav } from "#lib/utils/mainNav.ts";

describe("mainNav", () => {
  it("links Home, Transactions, Recurring, Budgets and Settings of the account in that order", () => {
    expect(mainNav("5")).toEqual([
      { href: "/a/5", label: "Home", icon: House },
      { href: "/a/5/transactions", label: "Transactions", icon: Receipt },
      { href: "/a/5/recurring", label: "Recurring", icon: Repeat },
      { href: "/a/5/budgets", label: "Budgets", icon: PiggyBank },
      { href: "/a/5/settings", label: "Settings", icon: Settings }
    ]);
  });
});
