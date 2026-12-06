<script lang="ts">
  import { navigating, page } from "$app/state";
  import { mainNav, type NavItem } from "#lib/utils/mainNav.ts";
  import { navCurrent } from "#lib/utils/nav.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";
  import { sidebar } from "#lib/utils/sidebar.svelte.ts";

  const [home, transactions, recurring, budgets, settings] = $derived(mainNav(pageAccount()));
  const main = $derived([home, transactions, recurring, budgets]);
  const shown = $derived(navigating.to?.url.pathname ?? page.url.pathname);
</script>

<nav aria-label="Main" class="flex h-full flex-col gap-1 px-3 py-4">
  <a
    class="mb-4 flex items-center gap-2 px-2.5 text-base font-bold whitespace-nowrap"
    href={home.href}
    title={sidebar.collapsed ? "Fintracker" : undefined}
  >
    <img alt="" class="shrink-0" height="24" src="/mark.svg" width="24" />
    <span class="nav-label">Fintracker</span>
  </a>
  {#each main as item (item.label)}
    {@render link(item)}
  {/each}
  <span class="flex-1"></span>
  {@render link(settings)}
</nav>

{#snippet link(item: NavItem)}
  <a
    aria-current={navCurrent(shown, item.href)}
    class="nav-item"
    href={item.href}
    title={sidebar.collapsed ? item.label : undefined}
  >
    <item.icon aria-hidden="true" class="shrink-0" size={18} />
    <span class="nav-label">{item.label}</span>
  </a>
{/snippet}
