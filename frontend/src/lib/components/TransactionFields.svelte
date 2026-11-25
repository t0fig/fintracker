<script lang="ts">
  import type { Transaction } from "#lib/api.ts";
  import RadioGroup from "./RadioGroup.svelte";
  import TagInput from "./TagInput.svelte";
  import { fromWireDate } from "#lib/utils/dates.ts";

  let {
    initial = {},
    errorFields = [],
    tagSuggestions = [],
    withDate = true
  }: {
    initial?: Partial<Transaction>;
    errorFields?: unknown[];
    tagSuggestions?: string[];
    withDate?: boolean;
  } = $props();

  const invalid = (field: string) => (errorFields.includes(field) ? "input-error" : "");

  // Seeded once from the incoming values; the form owns them after that.
  // svelte-ignore state_referenced_locally
  let category = $state(Number(initial.category ?? 1));
  // svelte-ignore state_referenced_locally
  let tags: string[] = $state([...(initial.tags ?? [])]);
</script>

<div class="flex flex-wrap items-start justify-center gap-6">
  <div class="flex flex-col gap-3">
    <label>
      <span class="field-label">Name</span>
      <input
        class="input w-56 {invalid('name')}"
        name="name"
        type="text"
        value={initial.name ?? ""}
      />
    </label>
    <label>
      <span class="field-label">Amount</span>
      <input
        class="input w-56 {invalid('amount')}"
        min="0.01"
        name="amount"
        step="0.01"
        type="number"
        value={initial.amount ?? ""}
      />
    </label>
    {#if withDate}
      <label>
        <span class="field-label">Date</span>
        <input
          class="input w-56"
          name="date"
          type="date"
          value={fromWireDate(initial.date) ?? ""}
        />
      </label>
    {/if}
  </div>
  <RadioGroup
    bind:value={category}
    legend="Category"
    name="category"
    options={[
      { value: 0, label: "Income" },
      { value: 1, label: "Expense" }
    ]}
  />
  <TagInput bind:value={tags} label="Tags" name="tags" suggestions={tagSuggestions} />
  <label>
    <span class="field-label">Description</span>
    <textarea class="input h-32 w-72" name="description" rows="4"
      >{initial.description ?? ""}</textarea
    >
  </label>
</div>
