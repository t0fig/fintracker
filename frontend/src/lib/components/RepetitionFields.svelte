<script lang="ts">
  import type { Category, EndingType, FrequencyType } from "#lib/api.ts";
  import type { RepetitionDraft } from "#lib/utils/builders.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { UNIT_LABELS } from "#lib/utils/labels.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TransactionFields from "#lib/components/TransactionFields.svelte";

  let {
    initial = {},
    errors = [],
    tagSuggestions = [],
    categories = []
  }: {
    initial?: RepetitionDraft;
    errors?: { field: string; message: string }[];
    tagSuggestions?: string[];
    categories?: Category[];
  } = $props();

  const id = $props.id();
  const error = (field: string) => fieldError(errors, field);
  const units = Object.entries(UNIT_LABELS) as [FrequencyType, string][];

  // svelte-ignore state_referenced_locally
  let frequencyType: FrequencyType = $state(initial.frequency?.type ?? "daily");
  // svelte-ignore state_referenced_locally
  let endingType: EndingType = $state(initial.ending_condition?.ending_type ?? "never");
</script>

<div class="flex flex-wrap justify-center gap-6">
  <fieldset class="flex flex-col gap-3">
    <legend class="field-label">Frequency</legend>
    <div class="flex items-center gap-2">
      <span aria-hidden="true">Every</span>
      <label>
        <span class="sr-only">Repeat every</span>
        <input
          aria-describedby={error("frequencyValue") ? `${id}-interval` : undefined}
          aria-invalid={Boolean(error("frequencyValue"))}
          class="input w-24"
          max="1000"
          min="1"
          name="frequencyValue"
          required
          type="number"
          value={initial.frequency?.value ?? ""}
        />
      </label>
      <label>
        <span class="sr-only">Unit</span>
        <select bind:value={frequencyType} class="input" name="frequencyType">
          {#each units as [value, label] (value)}
            <option {value}>{label}</option>
          {/each}
        </select>
      </label>
    </div>
    <FieldMessage id="{id}-interval" message={error("frequencyValue")} />
    <label>
      <span class="field-label">Starting date</span>
      <input
        aria-describedby={error("startDate") ? `${id}-start` : undefined}
        aria-invalid={Boolean(error("startDate"))}
        class="input w-56"
        name="startDate"
        required
        type="date"
        value={initial.start_date ?? ""}
      />
      <FieldMessage id="{id}-start" message={error("startDate")} />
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
        <span class="field-label">Number of times</span>
        <input
          aria-describedby={error("endingCount") ? `${id}-count` : undefined}
          aria-invalid={Boolean(error("endingCount"))}
          class="input w-56"
          max="10000"
          min="1"
          name="endingCount"
          required
          type="number"
          value={initial.ending_condition?.count ?? ""}
        />
        <FieldMessage id="{id}-count" message={error("endingCount")} />
      </label>
    {:else if endingType === "date"}
      <label>
        <span class="field-label">End date</span>
        <input
          aria-describedby={error("endingDate") ? `${id}-end` : undefined}
          aria-invalid={Boolean(error("endingDate"))}
          class="input w-56"
          name="endingDate"
          required
          type="date"
          value={initial.ending_condition?.ending_date ?? ""}
        />
        <FieldMessage id="{id}-end" message={error("endingDate")} />
      </label>
    {/if}
  </div>
</div>

<fieldset class="mt-6 w-full">
  <legend class="field-label text-center">Template of the scheduled transaction</legend>
  <TransactionFields
    {categories}
    {errors}
    initial={initial.transaction}
    {tagSuggestions}
    withDate={false}
  />
</fieldset>
