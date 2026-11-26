<script lang="ts">
  import "../app.css";
  import type { Snippet } from "svelte";
  import { page } from "$app/state";
  import Navigation from "#lib/components/Navigation.svelte";
  import ThemeToggle from "#lib/components/ThemeToggle.svelte";

  let { children }: { children: Snippet } = $props();

  let drawer: HTMLDialogElement | undefined = $state();
  const signedIn = $derived(Boolean(page.data.signedIn));
</script>

<div class="flex min-h-screen flex-col">
  <header
    class="sticky top-0 z-10 flex h-16 items-center justify-between gap-2 border-b border-slate-200 bg-white px-4 dark:border-slate-700 dark:bg-slate-800"
  >
    <div class="flex items-center gap-3">
      {#if signedIn}
        <button
          aria-label="Open menu"
          class="btn btn-ghost btn-sm lg:hidden"
          onclick={() => drawer?.showModal()}
          type="button"
        >
          ☰
        </button>
      {/if}
      <strong class="text-xl uppercase">Fintracker</strong>
    </div>
    <div class="flex items-center gap-2 sm:gap-3">
      {#if page.data.currentAccount}
        <span class="badge hidden text-sm whitespace-nowrap sm:inline-block">
          Account: {page.data.currentAccount.name}
        </span>
      {/if}
      <!-- Plain posts: the routes redirect to Keycloak, which a full page load follows. -->
      {#if signedIn}
        <form action="/signout" method="POST">
          <button class="btn btn-ghost btn-sm whitespace-nowrap" type="submit">Sign out</button>
        </form>
      {:else}
        <form action="/signin" method="POST">
          {#if page.data.returnTo}
            <input name="returnTo" type="hidden" value={page.data.returnTo} />
          {/if}
          <button class="btn btn-primary btn-sm whitespace-nowrap" type="submit">Sign in</button>
        </form>
      {/if}
      <ThemeToggle />
    </div>
  </header>

  <div class="flex flex-1">
    {#if signedIn}
      <aside
        class="sticky top-16 hidden h-[calc(100vh-4rem)] w-64 shrink-0 overflow-y-auto border-r border-slate-200 bg-white lg:block dark:border-slate-700 dark:bg-slate-800"
      >
        <Navigation />
      </aside>
      <dialog
        aria-label="Menu"
        bind:this={drawer}
        class="m-0 h-full max-h-none w-64 bg-white backdrop:bg-black/50 dark:bg-slate-800 dark:text-slate-100"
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
