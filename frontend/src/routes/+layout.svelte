<script lang="ts">
  import "../app.css";
  import type { Snippet } from "svelte";
  import { Menu } from "@lucide/svelte";
  import { page } from "$app/state";
  import Navigation from "#lib/components/Navigation.svelte";
  import ThemeToggle from "#lib/components/ThemeToggle.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Chip from "#lib/ui/Chip.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";

  let { children }: { children: Snippet } = $props();

  let drawer: HTMLDialogElement | undefined = $state();
  const signedIn = $derived(Boolean(page.data.signedIn));
</script>

<div class="flex min-h-screen flex-col">
  <header
    class="sticky top-0 z-10 flex h-16 items-center justify-between gap-2 border-b border-line bg-surface px-4"
  >
    <div class="flex items-center gap-3">
      {#if signedIn}
        <IconButton
          class="lg:hidden"
          icon={Menu}
          label="Open menu"
          onclick={() => drawer?.showModal()}
          type="button"
        />
      {/if}
      <span class="flex items-center gap-2 text-base font-bold">
        <img alt="" height="24" src="/mark.svg" width="24" />
        Fintracker
      </span>
    </div>
    <div class="flex items-center gap-2 sm:gap-3">
      {#if page.data.currentAccount}
        <Chip class="hidden whitespace-nowrap sm:inline-flex">
          Account: {page.data.currentAccount.name}
        </Chip>
      {/if}
      {#if signedIn}
        <form action="/signout" method="POST">
          <Button class="whitespace-nowrap" size="sm" type="submit">Sign out</Button>
        </form>
      {:else}
        <form action="/signin" method="POST">
          {#if page.data.returnTo}
            <input name="returnTo" type="hidden" value={page.data.returnTo} />
          {/if}
          <Button class="whitespace-nowrap" size="sm" type="submit" variant="primary">
            Sign in
          </Button>
        </form>
      {/if}
      <ThemeToggle />
    </div>
  </header>

  <div class="flex flex-1">
    {#if signedIn}
      <aside
        class="sticky top-16 hidden h-[calc(100vh-4rem)] w-64 shrink-0 overflow-y-auto border-r border-line bg-surface lg:block"
      >
        <Navigation />
      </aside>
      <dialog
        aria-label="Menu"
        bind:this={drawer}
        class="m-0 h-full max-h-none w-64 bg-surface text-fg backdrop:bg-black/50"
        onclick={(event) => event.target === drawer && drawer.close()}
      >
        {#if page.data.currentAccount}
          <p class="px-7 pt-4 text-sm font-semibold sm:hidden">
            Account: {page.data.currentAccount.name}
          </p>
        {/if}
        <Navigation onNavigate={() => drawer?.close()} />
      </dialog>
    {/if}
    <main class="min-w-0 flex-1">
      {@render children()}
    </main>
  </div>
</div>
