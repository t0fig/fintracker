<script lang="ts">
  import { navigating, page } from "$app/state";
  import { mainNav, type NavItem } from "#lib/utils/mainNav.ts";
  import { navCurrent } from "#lib/utils/nav.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";

  const [home, transactions, recurring, settings] = $derived(mainNav(pageAccount()));
  const main = $derived([home, transactions, recurring]);
  const shown = $derived(navigating.to?.url.pathname ?? page.url.pathname);
</script>

<nav aria-label="Main" class="flex h-full flex-col gap-1 px-3 py-4">
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- mainNav resolves it -->
  <a class="mb-4 flex items-center gap-2 px-2.5 text-base font-bold" href={home.href}>
    <img alt="" height="24" src="/mark.svg" width="24" />
    Fintracker
  </a>
  {#each main as item (item.label)}
    {@render link(item)}
  {/each}
  <span class="flex-1"></span>
  {@render link(settings)}
</nav>

{#snippet link(item: NavItem)}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- items hold resolved paths -->
  <a aria-current={navCurrent(shown, item.href)} class="nav-item" href={item.href}>
    <item.icon aria-hidden="true" size={18} />
    {item.label}
  </a>
{/snippet}
