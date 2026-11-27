<script lang="ts">
  import { MAX_TEXT } from "#lib/api.ts";
  import type { TransactionDraft } from "#lib/utils/builders.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";

  let {
    initial = {},
    errors = [],
    tagSuggestions = [],
    withDate = true
  }: {
    initial?: TransactionDraft;
    errors?: { field: string; message: string }[];
    tagSuggestions?: string[];
    withDate?: boolean;
  } = $props();

  const id = $props.id();
  const error = (field: string) => fieldError(errors, field);

  // Seeded once from the incoming values; the form owns them after that.
  // svelte-ignore state_referenced_locally
  let type = $state(initial.type ?? "expense");
  // svelte-ignore state_referenced_locally
  let tags: string[] = $state([...(initial.tags ?? [])]);
</script>

<div class="flex flex-wrap items-start justify-center gap-6">
  <div class="flex flex-col gap-3">
    <label>
      <span class="field-label">Payee</span>
      <input
        aria-describedby={error("payee") ? `${id}-payee` : undefined}
        aria-invalid={Boolean(error("payee"))}
        class="input w-56"
        maxlength={MAX_TEXT}
        name="payee"
        required
        type="text"
        value={initial.payee ?? ""}
      />
      <FieldMessage id="{id}-payee" message={error("payee")} />
    </label>
    <label>
      <span class="field-label">Amount</span>
      <input
        aria-describedby={error("amount") ? `${id}-amount` : undefined}
        aria-invalid={Boolean(error("amount"))}
        class="input w-56"
        min="0.01"
        name="amount"
        required
        step="0.01"
        type="number"
        value={initial.amount ?? ""}
      />
      <FieldMessage id="{id}-amount" message={error("amount")} />
    </label>
    {#if withDate}
      <label>
        <span class="field-label">Date</span>
        <input
          aria-describedby={error("date") ? `${id}-date` : undefined}
          aria-invalid={Boolean(error("date"))}
          class="input w-56"
          name="date"
          required
          type="date"
          value={initial.date ?? ""}
        />
        <FieldMessage id="{id}-date" message={error("date")} />
      </label>
    {/if}
  </div>
  <RadioGroup
    bind:value={type}
    legend="Type"
    name="type"
    options={[
      { value: "income", label: TYPE_LABELS.income },
      { value: "expense", label: TYPE_LABELS.expense }
    ]}
  />
  <div>
    <TagInput bind:value={tags} label="Tags" name="tags" suggestions={tagSuggestions} />
    <FieldMessage id="{id}-tags" message={error("tags")} />
  </div>
  <label>
    <span class="field-label">Memo</span>
    <textarea
      aria-describedby={error("memo") ? `${id}-memo` : undefined}
      aria-invalid={Boolean(error("memo"))}
      class="input h-32 w-72"
      maxlength={MAX_TEXT}
      name="memo"
      rows="4">{initial.memo ?? ""}</textarea
    >
    <FieldMessage id="{id}-memo" message={error("memo")} />
  </label>
</div>
