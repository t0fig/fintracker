<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";

  const notFound = $derived(page.status === 404);
  const heading = $derived(notFound ? "Page not found" : "Something went wrong");
</script>

<svelte:head>
  <title>{heading} · Fintracker</title>
</svelte:head>

<div class="flex flex-col items-center justify-center gap-4 p-8 text-center">
  <h1 class="text-2xl font-bold">{heading}</h1>
  {#if page.error?.message}
    <p>{page.error.message}</p>
  {/if}
  {#if !notFound}
    <p class="text-slate-600 dark:text-slate-300">Please try again in a moment.</p>
  {/if}
  <p class="text-sm text-slate-500 dark:text-slate-400">Error {page.status}</p>
  <a class="btn btn-primary" href={resolve("/")}>Go to the homepage</a>
</div>
