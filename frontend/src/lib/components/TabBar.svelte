<script lang="ts">
  import type { Component } from "svelte";
  import { House, Plus, Receipt, Repeat, Settings } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { navigating, page } from "$app/state";
  import { navCurrent } from "#lib/utils/nav.ts";
  import { openDialog } from "#lib/utils/dialog.ts";

  type Item = { href: string; label: string; icon: Component };

  const before: Item[] = [
    { href: resolve("/"), label: "Home", icon: House },
    { href: resolve("/transactions"), label: "Transactions", icon: Receipt }
  ];
  const after: Item[] = [
    { href: resolve("/recurring"), label: "Recurring", icon: Repeat },
    { href: resolve("/settings"), label: "Settings", icon: Settings }
  ];
  const recurring = $derived(page.url.pathname.startsWith("/recurring"));
  const shown = $derived(navigating.to?.url.pathname ?? page.url.pathname);
</script>

<nav
  aria-label="Main"
  class="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t border-line bg-surface pb-[env(safe-area-inset-bottom)] lg:hidden"
>
  {#each before as item (item.href)}
    {@render tab(item)}
  {/each}
  <a
    aria-label={recurring ? "Add recurring transaction" : "Add transaction"}
    class="flex flex-col items-center justify-center py-1.5"
    href={recurring ? resolve("/recurring/add") : resolve("/transactions/add")}
    onclick={openDialog}
    title={recurring ? "Add recurring transaction" : "Add transaction"}
  >
    <span class="grid size-11 place-items-center rounded-full bg-accent text-on-accent shadow-card">
      <Plus aria-hidden="true" size={22} />
    </span>
  </a>
  {#each after as item (item.href)}
    {@render tab(item)}
  {/each}
</nav>

{#snippet tab(item: Item)}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- items hold resolved paths -->
  <a aria-current={navCurrent(shown, item.href)} class="tab-item" href={item.href}>
    <item.icon aria-hidden="true" size={20} />
    {item.label}
  </a>
{/snippet}
