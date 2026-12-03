<script lang="ts">
  import { onMount, untrack } from "svelte";
  import { enhance, type SubmitFunction } from "$app/forms";
  import { page } from "$app/state";
  import type { Category, Transaction } from "#lib/api.ts";
  import Button from "#lib/ui/Button.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { toasts } from "#lib/utils/toasts.svelte.ts";
  import {
    actionQuery,
    bulkCategoryGroups,
    bulkProblem,
    selectionLabel
  } from "#lib/utils/transactionList.ts";

  let {
    list,
    categories,
    transactions,
    total,
    returnTo
  }: {
    list?: HTMLElement;
    categories: Category[];
    transactions: Transaction[];
    total: number;
    returnTo: string;
  } = $props();

  const bulkForm = createForm();
  let selectedCount = $state(0);
  let selectedTypes: string[] = $state([]);
  const countSelected = () => {
    const ticked = [...(list?.querySelectorAll<HTMLInputElement>("input[name=ids]:checked") ?? [])];
    selectedCount = ticked.length;
    selectedTypes = [...new Set(ticked.map((box) => box.dataset.type ?? ""))];
  };
  const selectAll = (checked: boolean) => {
    list?.querySelectorAll<HTMLInputElement>("input[name=ids]").forEach((box) => {
      box.checked = checked;
    });
    countSelected();
  };
  const groups = $derived(bulkCategoryGroups(categories, selectedTypes));
  let bulkCategory: HTMLSelectElement | undefined = $state();
  const bulkSubmit: SubmitFunction = (input) => {
    const problem = bulkProblem(input.formData);
    if (problem) {
      input.cancel();
      toasts.error(problem);
      bulkCategory?.focus();
      return;
    }
    return bulkForm.enhance(input);
  };
  let hydrated = $state(false);
  onMount(() => (hydrated = true));
  $effect(() => {
    const element = list;
    element?.addEventListener("change", countSelected);
    return () => element?.removeEventListener("change", countSelected);
  });
  $effect(() => {
    void transactions;
    untrack(() => selectAll(false));
  });
</script>

<form
  action="{actionQuery(page.url)}/categorise"
  aria-label="Change the selected transactions"
  class="sticky bottom-20 z-10 card flex flex-wrap items-center gap-2 p-2 shadow-card lg:bottom-4"
  id="bulk"
  method="post"
  use:enhance={bulkSubmit}
>
  <input name="return_to" type="hidden" value={returnTo} />
  {#if hydrated}
    <span aria-live="polite" class="px-2 text-sm font-medium tabular-nums">
      {selectionLabel(selectedCount, total, transactions.length)}
    </span>
    <Button
      class="min-w-24"
      onclick={() => selectAll(selectedCount < transactions.length)}
      size="sm"
      type="button"
    >
      {selectedCount < transactions.length ? "Select all" : "Clear"}
    </Button>
  {:else}
    <span class="px-2 text-sm font-medium">Tick rows, then</span>
  {/if}
  <span class="flex-1"></span>
  <label class="flex items-center gap-2">
    <span class="sr-only">Category for the selected transactions</span>
    <select bind:this={bulkCategory} class="input w-52" name="category_id">
      <option disabled selected value="">Set category...</option>
      <option value="none">Uncategorized</option>
      {#each groups as group (group.name)}
        <optgroup label={group.name}>
          {#each group.categories as category (category.id)}
            <option value={String(category.id)}>{category.icon} {category.name}</option>
          {/each}
        </optgroup>
      {/each}
    </select>
  </label>
  <Button aria-busy={bulkForm.pending} disabled={bulkForm.pending} variant="primary">Apply</Button>
</form>
