<script lang="ts">
  import { clampPage, pageCount } from "#lib/utils/pagination.ts";

  let {
    total,
    page = $bindable(0),
    size = $bindable(5),
    sizes = [5, 10, 25]
  }: { total: number; page?: number; size?: number; sizes?: number[] } = $props();

  const pages = $derived(pageCount(total, size));
  $effect(() => {
    page = clampPage(page, total, size);
  });
</script>

<nav aria-label="Pagination" class="flex flex-wrap items-center justify-center gap-2 p-3">
  <label class="flex items-center gap-2 text-sm">
    Per page
    <select bind:value={size} class="input py-1">
      {#each sizes as option (option)}
        <option value={option}>{option}</option>
      {/each}
    </select>
  </label>
  <button class="btn btn-ghost btn-sm" disabled={page === 0} onclick={() => (page = 0)}>«</button>
  <button class="btn btn-ghost btn-sm" disabled={page === 0} onclick={() => (page -= 1)}>‹</button>
  <span class="text-sm">Page {page + 1} of {pages}</span>
  <button class="btn btn-ghost btn-sm" disabled={page >= pages - 1} onclick={() => (page += 1)}>
    ›
  </button>
  <button
    class="btn btn-ghost btn-sm"
    disabled={page >= pages - 1}
    onclick={() => (page = pages - 1)}
  >
    »
  </button>
</nav>
