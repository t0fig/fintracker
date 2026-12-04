import type { Component } from "svelte";
import { House, PiggyBank, Receipt, Repeat, Settings } from "@lucide/svelte";
import { resolve } from "$app/paths";
import type { ResolvedPathname } from "$app/types";

export type NavItem = { href: ResolvedPathname; label: string; icon: Component };

export const mainNav = (account: string): [NavItem, NavItem, NavItem, NavItem, NavItem] => [
  { href: resolve("/a/[account=integer]", { account }), label: "Home", icon: House },
  {
    href: resolve("/a/[account=integer]/transactions", { account }),
    label: "Transactions",
    icon: Receipt
  },
  {
    href: resolve("/a/[account=integer]/recurring", { account }),
    label: "Recurring",
    icon: Repeat
  },
  {
    href: resolve("/a/[account=integer]/budgets", { account }),
    label: "Budgets",
    icon: PiggyBank
  },
  {
    href: resolve("/a/[account=integer]/settings", { account }),
    label: "Settings",
    icon: Settings
  }
];
