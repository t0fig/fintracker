<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import Button from "#lib/ui/Button.svelte";

  const notFound = $derived(page.status === 404);
  const heading = $derived(notFound ? "Not found" : "Something went wrong");
  const back = $derived.by(() => {
    const path = page.url.pathname;
    if (path.startsWith("/transactions"))
      return { href: resolve("/transactions"), label: "Back to transactions" };
    if (path.startsWith("/recurring"))
      return { href: resolve("/recurring"), label: "Back to recurring" };
    if (path.startsWith("/settings") || path.startsWith("/accounts"))
      return { href: resolve("/settings"), label: "Back to settings" };
    return { href: resolve("/"), label: "Go to Home" };
  });
</script>

<svelte:head>
  <title>{heading} · Fintracker</title>
</svelte:head>

<div class="flex flex-col items-center justify-center gap-4 p-8 text-center">
  <h1 class="text-2xl font-bold">{heading}</h1>
  {#if notFound}
    <p class="text-muted">It may have been deleted, or the link is wrong.</p>
  {:else}
    <p>{page.error?.message || "Please try again in a moment."}</p>
    <p class="text-sm text-muted">Error {page.status}</p>
  {/if}
  <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved above -->
  <Button href={back.href} variant="primary">{back.label}</Button>
</div>
