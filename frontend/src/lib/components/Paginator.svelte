<script lang="ts">
  import { ChevronLeft, ChevronRight, ChevronsLeft, ChevronsRight } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import { clampPage, pageCount } from "#lib/utils/pagination.ts";

  let {
    total,
    page = $bindable(0),
    size = $bindable(5),
    sizes = [5, 10, 25]
  }: { total: number; page?: number; size?: number; sizes?: number[] } = $props();

  const pages = $derived(pageCount(total, size));
  const current = $derived(clampPage(page, total, size));
</script>

<nav aria-label="Pagination" class="flex flex-wrap items-center justify-center gap-2 p-3">
  <label class="flex items-center gap-2 text-sm text-muted">
    Per page
    <select bind:value={size} class="input py-1">
      {#each sizes as option (option)}
        <option value={option}>{option}</option>
      {/each}
    </select>
  </label>
  <IconButton
    disabled={current === 0}
    icon={ChevronsLeft}
    label="First page"
    onclick={() => (page = 0)}
    size="sm"
    type="button"
    variant="secondary"
  />
  <IconButton
    disabled={current === 0}
    icon={ChevronLeft}
    label="Previous page"
    onclick={() => (page = current - 1)}
    size="sm"
    type="button"
    variant="secondary"
  />
  <span class="text-sm text-muted">Page {current + 1} of {pages}</span>
  <IconButton
    disabled={current >= pages - 1}
    icon={ChevronRight}
    label="Next page"
    onclick={() => (page = current + 1)}
    size="sm"
    type="button"
    variant="secondary"
  />
  <IconButton
    disabled={current >= pages - 1}
    icon={ChevronsRight}
    label="Last page"
    onclick={() => (page = pages - 1)}
    size="sm"
    type="button"
    variant="secondary"
  />
</nav>
