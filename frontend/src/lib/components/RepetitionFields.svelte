<script lang="ts">
  import { onMount } from "svelte";
  import type { Category, EndingType, FrequencyType, Payee } from "#lib/api.ts";
  import type { RepetitionDraft } from "#lib/utils/builders.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { UNIT_LABELS } from "#lib/utils/labels.ts";
  import { todayIso } from "#lib/utils/period.ts";
  import { backfillNote, scheduleSentence } from "#lib/utils/recurring.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TransactionFields from "#lib/components/TransactionFields.svelte";

  let {
    initial = {},
    errors = [],
    tagSuggestions = [],
    categories = [],
    payees = [],
    editing = false
  }: {
    initial?: RepetitionDraft;
    errors?: { field: string; message: string }[];
    tagSuggestions?: string[];
    categories?: Category[];
    payees?: Payee[];
    editing?: boolean;
  } = $props();

  const id = $props.id();
  const error = (field: string) => fieldError(errors, field);
  const units = Object.entries(UNIT_LABELS) as [FrequencyType, string][];

  // Seeded once from the incoming values; the form owns them after that.
  // svelte-ignore state_referenced_locally
  let frequencyType: FrequencyType = $state(initial.frequency?.type ?? "monthly");
  // svelte-ignore state_referenced_locally
  let frequencyValue: number | undefined = $state(initial.frequency?.value ?? 1);
  // svelte-ignore state_referenced_locally
  let startDate = $state(initial.start_date ?? "");
  // svelte-ignore state_referenced_locally
  let endingType: EndingType = $state(initial.ending_condition?.ending_type ?? "never");
  // svelte-ignore state_referenced_locally
  let endingCount: number | undefined = $state(initial.ending_condition?.count ?? undefined);
  // svelte-ignore state_referenced_locally
  let endingDate = $state(initial.ending_condition?.ending_date ?? "");

  const draft = $derived({
    start_date: startDate,
    frequency: { type: frequencyType, value: frequencyValue },
    ending_condition: {
      ending_type: endingType,
      count: endingCount ?? null,
      ending_date: endingDate || null
    }
  });
  const sentence = $derived(scheduleSentence(draft, todayIso()));
  const backfill = $derived(editing ? "" : backfillNote(draft, todayIso()));
  let mounted = $state(false);
  onMount(() => (mounted = true));
</script>

<div class="flex flex-col gap-6">
  <TransactionFields
    {categories}
    {errors}
    initial={initial.transaction}
    {payees}
    {tagSuggestions}
    withDate={false}
  />

  <fieldset class="flex flex-col gap-4 border-t border-line pt-5">
    <legend class="float-left w-full text-base font-semibold">Schedule</legend>
    <div class="grid grid-cols-1 gap-x-5 gap-y-4 sm:grid-cols-2">
      <div>
        <span aria-hidden="true" class="field-label">Repeats</span>
        <div class="flex items-center gap-2">
          <span aria-hidden="true">Every</span>
          <label>
            <span class="sr-only">Repeat every</span>
            <input
              aria-describedby={error("frequencyValue") ? `${id}-interval` : undefined}
              aria-invalid={Boolean(error("frequencyValue"))}
              bind:value={frequencyValue}
              class="input w-20"
              inputmode="numeric"
              max="1000"
              min="1"
              name="frequencyValue"
              required
              type="number"
            />
          </label>
          <label class="min-w-0 flex-1">
            <span class="sr-only">Unit</span>
            <select bind:value={frequencyType} class="input w-full" name="frequencyType">
              {#each units as [value, label] (value)}
                <option {value}>{label}</option>
              {/each}
            </select>
          </label>
        </div>
        <FieldMessage id="{id}-interval" message={error("frequencyValue")} />
      </div>
      <label>
        <span class="field-label">Starting</span>
        <input
          aria-describedby={error("startDate") ? `${id}-start` : undefined}
          aria-invalid={Boolean(error("startDate"))}
          bind:value={startDate}
          class="input w-full"
          name="startDate"
          required
          type="date"
        />
        <FieldMessage id="{id}-start" message={error("startDate")} />
      </label>
      <div class="sm:col-span-2">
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
      </div>
      <label class="ends-count">
        <span class="field-label">Number of times</span>
        <input
          aria-describedby={error("endingCount") ? `${id}-count` : undefined}
          aria-invalid={Boolean(error("endingCount"))}
          bind:value={endingCount}
          class="input w-full"
          inputmode="numeric"
          max="10000"
          min="1"
          name="endingCount"
          type="number"
        />
        <FieldMessage id="{id}-count" message={error("endingCount")} />
      </label>
      <label class="ends-date">
        <span class="field-label">End date</span>
        <input
          aria-describedby={error("endingDate") ? `${id}-end` : undefined}
          aria-invalid={Boolean(error("endingDate"))}
          bind:value={endingDate}
          class="input w-full"
          name="endingDate"
          type="date"
        />
        <FieldMessage id="{id}-end" message={error("endingDate")} />
      </label>
    </div>
    {#if mounted}
      <div aria-live="polite" class={["text-sm", sentence && "rounded-card bg-subtle px-3 py-2"]}>
        <p>{sentence}</p>
        {#if backfill}<p class="mt-1 text-muted">{backfill}</p>{/if}
      </div>
    {/if}
  </fieldset>
</div>
