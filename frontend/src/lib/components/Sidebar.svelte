<script lang="ts">
  import type { Component } from "svelte";
  import { ArrowDownToLine, House, PiggyBank, Receipt, Repeat, Settings } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { navCurrent } from "#lib/utils/nav.ts";

  type Item = { href: string; label: string; icon: Component };

  const main: Item[] = [
    { href: resolve("/"), label: "Home", icon: House },
    { href: resolve("/transactions"), label: "Transactions", icon: Receipt },
    { href: resolve("/repetitions"), label: "Recurring", icon: Repeat },
    { href: resolve("/import"), label: "Import", icon: ArrowDownToLine }
  ];
  const soon = [{ label: "Budgets", icon: PiggyBank }];
  const settings: Item = { href: resolve("/settings"), label: "Settings", icon: Settings };
</script>

<nav aria-label="Main" class="flex h-full flex-col gap-1 px-3 py-4">
  <a class="mb-4 flex items-center gap-2 px-2.5 text-base font-bold" href={resolve("/")}>
    <img alt="" height="24" src="/mark.svg" width="24" />
    Fintracker
  </a>
  {#each main as item (item.href)}
    {@render link(item)}
  {/each}
  {#each soon as item (item.label)}
    <span aria-disabled="true" class="nav-item opacity-60">
      <item.icon aria-hidden="true" size={18} />
      {item.label}
      <span class="ml-auto text-xs">Soon</span>
    </span>
  {/each}
  <span class="flex-1"></span>
  {@render link(settings)}
</nav>

{#snippet link(item: Item)}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- items hold resolved paths -->
  <a aria-current={navCurrent(page.url.pathname, item.href)} class="nav-item" href={item.href}>
    <item.icon aria-hidden="true" size={18} />
    {item.label}
  </a>
{/snippet}
