<script lang="ts">
  import { LogOut, Settings } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { pageAccount } from "#lib/utils/pageAccount.ts";
  import Menu from "#lib/ui/Menu.svelte";

  const name = $derived(page.data.username ?? "Account");
  const account = $derived(pageAccount());
</script>

<Menu label="User menu">
  {#snippet trigger()}
    <span
      aria-hidden="true"
      class="grid size-7 place-items-center rounded-full bg-accent-soft text-xs font-bold text-accent-fg uppercase"
    >
      {name.slice(0, 2)}
    </span>
  {/snippet}
  <p class="menu-label">Signed in as <strong class="text-fg">{name}</strong></p>
  <hr />
  {#if account}
    <a class="menu-item" href={resolve("/a/[account=integer]/settings", { account })}>
      <Settings aria-hidden="true" size={16} />
      Settings
    </a>
  {/if}
  <form action="/signout" method="POST">
    <button class="menu-item" type="submit">
      <LogOut aria-hidden="true" size={16} />
      Sign out
    </button>
  </form>
</Menu>
