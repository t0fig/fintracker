<script lang="ts">
  import type { Repetition } from "#lib/api.ts";
  import RadioGroup from "./RadioGroup.svelte";
  import TransactionFields from "./TransactionFields.svelte";
  import { fromWireDate } from "#lib/utils/dates.ts";

  let {
    initial,
    errorFields = [],
    tagSuggestions = []
  }: {
    initial?: Partial<Repetition>;
    errorFields?: unknown[];
    tagSuggestions?: string[];
  } = $props();

  const invalid = (field: string) => (errorFields.includes(field) ? "input-error" : "");

  // svelte-ignore state_referenced_locally
  let frequencyType = $state(initial?.frequency?.type ?? "daily");
  // svelte-ignore state_referenced_locally
  let endingType = $state(initial?.ending_condition?.ending_type ?? "never");
</script>

<div class="flex flex-wrap justify-center gap-6">
  <fieldset class="flex flex-col gap-3">
    <legend class="field-label">Frequency</legend>
    <div class="flex items-center gap-2">
      <span>Every</span>
      <label>
        <span class="sr-only">Interval</span>
        <input
          class="input w-24 {invalid('frequencyValue')}"
          min="1"
          name="frequencyValue"
          type="number"
          value={initial?.frequency?.value ?? ""}
        />
      </label>
      <label>
        <span class="sr-only">Unit</span>
        <select bind:value={frequencyType} class="input" name="frequencyType">
          <option value="daily">days</option>
          <option value="weekly">weeks</option>
          <option value="monthly">months</option>
          <option value="yearly">years</option>
        </select>
      </label>
    </div>
    <label>
      <span class="field-label">Starting date</span>
      <input
        class="input w-56 {invalid('startDate')}"
        name="startDate"
        type="date"
        value={fromWireDate(initial?.start_date) ?? ""}
      />
    </label>
  </fieldset>

  <div class="flex flex-col gap-3">
    <RadioGroup
      bind:value={endingType}
      legend="Ends"
      name="endingType"
      options={[
        { value: "never", label: "Never" },
        { value: "count", label: "After a number of times" },
        { value: "date", label: "On a date" }
      ]}
    />
    {#if endingType === "count"}
      <label>
        <span class="field-label">Count</span>
        <input
          class="input w-56 {invalid('endingCount')}"
          min="1"
          name="endingCount"
          type="number"
          value={initial?.ending_condition?.count ?? ""}
        />
      </label>
    {:else if endingType === "date"}
      <label>
        <span class="field-label">End date</span>
        <input
          class="input w-56 {invalid('endingDate')}"
          name="endingDate"
          type="date"
          value={fromWireDate(initial?.ending_condition?.ending_date) ?? ""}
        />
      </label>
    {/if}
  </div>
</div>

<fieldset class="mt-6 w-full">
  <legend class="field-label text-center">Template of the scheduled transaction</legend>
  <TransactionFields
    {errorFields}
    initial={initial?.transaction}
    {tagSuggestions}
    withDate={false}
  />
</fieldset>
