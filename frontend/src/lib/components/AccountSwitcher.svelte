<script lang="ts">
  import { Check, ChevronsUpDown, Plus, Settings2 } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import Menu from "#lib/ui/Menu.svelte";
  import { openDialog } from "#lib/utils/dialog.ts";

  const current = $derived(page.data.currentAccount);
  const accounts = $derived(page.data.accounts ?? []);
  const returnTo = $derived(page.url.pathname + page.url.search);
</script>

{#if current}
  <Menu
    align="start"
    class="border border-line bg-surface text-fg"
    label="{current.name}, switch account"
  >
    {#snippet trigger()}
      <span class="max-w-40 truncate">{current.name}</span>
      <ChevronsUpDown aria-hidden="true" class="text-muted" size={16} />
    {/snippet}
    <p class="menu-label">Accounts</p>
    {#each accounts as account (account.id)}
      <form action="/switch-account" method="post">
        <input name="id" type="hidden" value={account.id} />
        <input name="returnTo" type="hidden" value={returnTo} />
        <button
          aria-current={account.id === current.id ? "true" : undefined}
          class="menu-item"
          type="submit"
        >
          <span class="min-w-0 flex-1 truncate">{account.name}</span>
          <span class="shrink-0 text-xs text-muted">{account.currency}</span>
          {#if account.id === current.id}
            <Check aria-hidden="true" class="shrink-0" size={16} />
          {/if}
        </button>
      </form>
    {/each}
    <hr />
    <a
      class="menu-item"
      href="{resolve('/accounts/[id=integer]', {
        id: String(current.id)
      })}?from={encodeURIComponent(returnTo)}"
      onclick={openDialog}
    >
      <Settings2 aria-hidden="true" class="shrink-0" size={16} />
      <span class="min-w-0 truncate">Edit {current.name}</span>
    </a>
    <a class="menu-item" href={resolve("/accounts/new")} onclick={openDialog}>
      <Plus aria-hidden="true" size={16} />
      Add account
    </a>
  </Menu>
{/if}
