<script lang="ts">
  import { pageCount } from "#lib/utils/pagination.ts";

  let {
    page,
    size,
    total,
    hrefFor
  }: { page: number; size: number; total: number; hrefFor: (page: number) => string } = $props();

  const pages = $derived(pageCount(total, size));
  const links = $derived([
    { label: "First page", glyph: "«", target: 1, disabled: page <= 1 },
    { label: "Previous page", glyph: "‹", target: page - 1, disabled: page <= 1 },
    { label: "Next page", glyph: "›", target: page + 1, disabled: page >= pages },
    { label: "Last page", glyph: "»", target: pages, disabled: page >= pages }
  ]);
</script>

<nav aria-label="Pagination" class="flex flex-wrap items-center justify-center gap-2 p-3">
  {#each links.slice(0, 2) as link (link.label)}
    {@render pageLink(link)}
  {/each}
  <span class="text-sm">Page {page} of {pages}</span>
  {#each links.slice(2) as link (link.label)}
    {@render pageLink(link)}
  {/each}
</nav>

{#snippet pageLink(link: { label: string; glyph: string; target: number; disabled: boolean })}
  {#if link.disabled}
    <span aria-disabled="true" class="btn btn-ghost btn-sm opacity-50">
      <span aria-hidden="true">{link.glyph}</span><span class="sr-only">{link.label}</span>
    </span>
  {:else}
    <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- hrefFor returns resolved URLs -->
    <a aria-label={link.label} class="btn btn-ghost btn-sm" href={hrefFor(link.target)}>
      <span aria-hidden="true">{link.glyph}</span>
    </a>
  {/if}
{/snippet}
