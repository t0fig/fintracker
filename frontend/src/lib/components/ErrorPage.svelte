<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import Button from "#lib/ui/Button.svelte";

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
    <p class="text-muted">Please try again in a moment.</p>
  {/if}
  <p class="text-sm text-muted">Error {page.status}</p>
  <Button href={resolve("/")} variant="primary">Go to the homepage</Button>
</div>
