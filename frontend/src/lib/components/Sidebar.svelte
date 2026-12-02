<script lang="ts">
  import type { Component } from "svelte";
  import { House, Receipt, Repeat, Settings } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { navigating, page } from "$app/state";
  import { navCurrent } from "#lib/utils/nav.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";

  type Item = { href: string; label: string; icon: Component };

  const account = $derived(pageAccount());
  const home = $derived(resolve("/a/[account=integer]", { account }));
  const main: Item[] = $derived([
    { href: home, label: "Home", icon: House },
    {
      href: resolve("/a/[account=integer]/transactions", { account }),
      label: "Transactions",
      icon: Receipt
    },
    {
      href: resolve("/a/[account=integer]/recurring", { account }),
      label: "Recurring",
      icon: Repeat
    }
  ]);
  const settings: Item = $derived({
    href: resolve("/a/[account=integer]/settings", { account }),
    label: "Settings",
    icon: Settings
  });
  const shown = $derived(navigating.to?.url.pathname ?? page.url.pathname);
</script>

<nav aria-label="Main" class="flex h-full flex-col gap-1 px-3 py-4">
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved above -->
  <a class="mb-4 flex items-center gap-2 px-2.5 text-base font-bold" href={home}>
    <img alt="" height="24" src="/mark.svg" width="24" />
    Fintracker
  </a>
  {#each main as item (item.label)}
    {@render link(item)}
  {/each}
  <span class="flex-1"></span>
  {@render link(settings)}
</nav>

{#snippet link(item: Item)}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- items hold resolved paths -->
  <a aria-current={navCurrent(shown, item.href)} class="nav-item" href={item.href}>
    <item.icon aria-hidden="true" size={18} />
    {item.label}
  </a>
{/snippet}
