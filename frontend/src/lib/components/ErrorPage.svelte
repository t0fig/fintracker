<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import Button from "#lib/ui/Button.svelte";
  import { sectionOf } from "#lib/utils/accountPaths.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";

  const notFound = $derived(page.status === 404);
  const heading = $derived(notFound ? "Not found" : "Something went wrong");
  const account = $derived(pageAccount() || undefined);
  const back = $derived.by(() => {
    if (!account) return { href: resolve("/"), label: "Go to Home" };
    const path = page.url.pathname;
    const section = sectionOf(path);
    if (section === "transactions")
      return {
        href: resolve("/a/[account=integer]/transactions", { account }),
        label: "Back to transactions"
      };
    if (section === "recurring")
      return {
        href: resolve("/a/[account=integer]/recurring", { account }),
        label: "Back to recurring"
      };
    if (section === "settings" || path.startsWith("/accounts"))
      return {
        href: resolve("/a/[account=integer]/settings", { account }),
        label: "Back to settings"
      };
    return { href: resolve("/a/[account=integer]", { account }), label: "Go to Home" };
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
