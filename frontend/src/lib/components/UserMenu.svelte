<script lang="ts">
  import { LogOut } from "@lucide/svelte";
  import { page } from "$app/state";
  import Menu from "#lib/ui/Menu.svelte";

  const name = $derived(page.data.username ?? "Account");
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
  <form action="/signout" method="POST">
    <button class="menu-item" type="submit">
      <LogOut aria-hidden="true" size={16} />
      Sign out
    </button>
  </form>
</Menu>
