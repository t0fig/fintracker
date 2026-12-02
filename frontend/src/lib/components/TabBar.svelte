<script lang="ts">
  import { Plus } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { navigating, page } from "$app/state";
  import { sectionOf } from "#lib/utils/accountPaths.ts";
  import { mainNav, type NavItem } from "#lib/utils/mainNav.ts";
  import { navCurrent } from "#lib/utils/nav.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";
  import { openDialog } from "#lib/utils/dialog.ts";

  const account = $derived(pageAccount());
  const items = $derived(mainNav(account));
  const before = $derived(items.slice(0, 2));
  const after = $derived(items.slice(2));
  const recurring = $derived(sectionOf(page.url.pathname) === "recurring");
  const shown = $derived(navigating.to?.url.pathname ?? page.url.pathname);
</script>

<nav
  aria-label="Main"
  class="fixed inset-x-0 bottom-0 z-20 grid grid-cols-5 border-t border-line bg-surface pb-[env(safe-area-inset-bottom)] lg:hidden"
>
  {#each before as item (item.label)}
    {@render tab(item)}
  {/each}
  <a
    aria-label={recurring ? "Add recurring transaction" : "Add transaction"}
    class="flex flex-col items-center justify-center py-1.5"
    href={recurring
      ? resolve("/a/[account=integer]/recurring/add", { account })
      : resolve("/a/[account=integer]/transactions/add", { account })}
    onclick={openDialog}
    title={recurring ? "Add recurring transaction" : "Add transaction"}
  >
    <span class="grid size-11 place-items-center rounded-full bg-accent text-on-accent shadow-card">
      <Plus aria-hidden="true" size={22} />
    </span>
  </a>
  {#each after as item (item.label)}
    {@render tab(item)}
  {/each}
</nav>

{#snippet tab(item: NavItem)}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- items hold resolved paths -->
  <a aria-current={navCurrent(shown, item.href)} class="tab-item" href={item.href}>
    <item.icon aria-hidden="true" size={20} />
    {item.label}
  </a>
{/snippet}
