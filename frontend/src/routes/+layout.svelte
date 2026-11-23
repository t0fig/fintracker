<script lang="ts">
  import "../app.css";
  import type { Snippet } from "svelte";
  import { page } from "$app/state";
  import Navigation from "$lib/components/Navigation.svelte";
  import ThemeToggle from "$lib/components/ThemeToggle.svelte";

  let { children }: { children: Snippet } = $props();

  let drawer: HTMLDialogElement | undefined = $state();
  const signedIn = $derived(Boolean(page.data.session));
</script>

<div class="flex h-full flex-col">
  <header
    class="flex items-center justify-between gap-3 border-b border-slate-200 bg-white px-4 py-3 dark:border-slate-700 dark:bg-slate-800"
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
    <div class="flex items-center gap-3">
      {#if page.data.currentAccount}
        <span class="badge text-sm">Account: {page.data.currentAccount.name}</span>
      {/if}
      <!-- Plain posts: the routes redirect to Keycloak, which a full page load follows. -->
      {#if signedIn}
        <form action="/signout" method="POST">
          <button class="btn btn-ghost btn-sm" type="submit">Sign out</button>
        </form>
      {:else}
        <form action="/signin" method="POST">
          <input name="providerId" type="hidden" value="keycloak" />
          <button class="btn btn-primary btn-sm" type="submit">Sign in</button>
        </form>
      {/if}
      <ThemeToggle />
    </div>
  </header>

  <div class="flex min-h-0 flex-1">
    {#if signedIn}
      <aside
        class="hidden w-64 shrink-0 overflow-y-auto border-r border-slate-200 bg-white lg:block dark:border-slate-700 dark:bg-slate-800"
      >
        <Navigation />
      </aside>
      <dialog
        aria-label="Menu"
        bind:this={drawer}
        class="m-0 h-full max-h-none w-64 bg-white backdrop:bg-black/50 dark:bg-slate-800 dark:text-slate-100"
        onclick={(event) => event.target === drawer && drawer.close()}
      >
        <Navigation onNavigate={() => drawer?.close()} />
      </dialog>
    {/if}
    <main class="min-w-0 flex-1 overflow-y-auto">
      {@render children()}
    </main>
  </div>
</div>
