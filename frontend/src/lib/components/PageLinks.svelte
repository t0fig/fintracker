<script lang="ts">
  import type { Component } from "svelte";
  import { ChevronLeft, ChevronRight, ChevronsLeft, ChevronsRight } from "@lucide/svelte";
  import { pageCount } from "#lib/utils/pagination.ts";

  let {
    page,
    size,
    total,
    hrefFor
  }: { page: number; size: number; total: number; hrefFor: (page: number) => string } = $props();

  type Link = { label: string; icon: Component; target: number; disabled: boolean };

  const pages = $derived(pageCount(total, size));
  const links: Link[] = $derived([
    { label: "First page", icon: ChevronsLeft, target: 1, disabled: page <= 1 },
    { label: "Previous page", icon: ChevronLeft, target: page - 1, disabled: page <= 1 },
    { label: "Next page", icon: ChevronRight, target: page + 1, disabled: page >= pages },
    { label: "Last page", icon: ChevronsRight, target: pages, disabled: page >= pages }
  ]);
</script>

<nav aria-label="Pagination" class="flex flex-wrap items-center justify-center gap-2 p-3">
  {#each links.slice(0, 2) as link (link.label)}
    {@render pageLink(link)}
  {/each}
  <span class="text-sm text-muted">Page {page} of {pages}</span>
  {#each links.slice(2) as link (link.label)}
    {@render pageLink(link)}
  {/each}
</nav>

{#snippet pageLink(link: Link)}
  {#if link.disabled}
    <span aria-disabled="true" class="btn btn-secondary btn-sm btn-icon opacity-50">
      <link.icon aria-hidden="true" size={16} /><span class="sr-only">{link.label}</span>
    </span>
  {:else}
    <!-- eslint-disable svelte/no-navigation-without-resolve -- hrefFor returns resolved URLs -->
    <a
      aria-label={link.label}
      class="btn btn-secondary btn-sm btn-icon"
      href={hrefFor(link.target)}
      title={link.label}
    >
      <link.icon aria-hidden="true" size={16} />
    </a>
    <!-- eslint-enable svelte/no-navigation-without-resolve -->
  {/if}
{/snippet}
