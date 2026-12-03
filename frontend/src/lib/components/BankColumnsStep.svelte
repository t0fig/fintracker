<script lang="ts">
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import {
    amountMode,
    COLUMN_SELECTS,
    columnValue,
    DATE_FORMATS,
    SEPARATORS,
    type BankMapping,
    type BankPreview
  } from "#lib/utils/bankImport.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let {
    account,
    content,
    preview,
    mapping
  }: { account: string; content: string; preview: BankPreview; mapping: BankMapping } = $props();

  const mappingForm = createForm();
  let mode = $derived(amountMode(mapping));
</script>

<Card aria-labelledby="columns-heading">
  <h2 id="columns-heading">Match the columns</h2>
  <p class="mt-1 text-muted">
    {preview.total} rows found. The first ones are shown as they are in the file.
  </p>
  <div class="mt-4 overflow-x-auto rounded-card border border-line">
    <table class="data-table text-left">
      <caption class="sr-only">First rows of the statement</caption>
      <thead>
        <tr>
          {#each preview.columns ?? [] as column, index (index)}
            <th scope="col">{column}</th>
          {/each}
        </tr>
      </thead>
      <tbody>
        {#each preview.rows ?? [] as row, index (index)}
          <tr>
            {#each row as cell, cellIndex (cellIndex)}
              <td class="whitespace-nowrap">{cell}</td>
            {/each}
          </tr>
        {/each}
      </tbody>
    </table>
  </div>
  <form
    action="?/check"
    class="group mt-5 flex flex-col gap-5"
    method="post"
    use:enhance={mappingForm.enhance}
  >
    <textarea hidden name="content">{content}</textarea>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      {#each COLUMN_SELECTS as field (field.name)}
        {@render columnSelect(field.name, field.label, field.optional)}
      {/each}
    </div>
    <fieldset class="flex flex-col gap-3">
      <RadioGroup
        bind:value={mode}
        legend="Amounts"
        name="amount_mode"
        options={[
          { value: "single", label: "One column, minus for spending" },
          { value: "split", label: "Two columns, Paid out and Paid in" }
        ]}
      />
      <div
        class="grid grid-cols-1 gap-4 group-has-[input[value=split]:checked]:hidden sm:grid-cols-3"
      >
        {@render columnSelect("amount_column", "Amount", false)}
      </div>
      <div class="hidden gap-4 group-has-[input[value=split]:checked]:grid sm:grid-cols-3">
        {@render columnSelect("debit_column", "Paid out (debit)", true)}
        {@render columnSelect("credit_column", "Paid in (credit)", true)}
      </div>
    </fieldset>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <label>
        <span class="field-label">Date format</span>
        <select class="input w-full" name="date_format" value={mapping.date_format ?? ""}>
          {#each DATE_FORMATS as format (format.value)}
            <option value={format.value}>{format.example}</option>
          {/each}
        </select>
      </label>
      <label>
        <span class="field-label">Separator</span>
        <select class="input w-full" name="separator" value={mapping.separator ?? ","}>
          {#each SEPARATORS as option (option.value)}
            <option value={option.value}>{option.label}</option>
          {/each}
        </select>
      </label>
    </div>
    <div class="flex flex-wrap gap-6">
      <label class="flex items-center gap-2">
        <input
          checked={mapping.decimal_comma}
          class="rounded"
          name="decimal_comma"
          type="checkbox"
          value="true"
        />
        Decimal comma (1.234,56)
      </label>
      <label class="flex items-center gap-2 group-has-[input[value=split]:checked]:hidden">
        <input
          checked={mapping.positive_is_spending}
          class="rounded"
          name="positive_is_spending"
          type="checkbox"
          value="true"
        />
        Positive amounts are spending
      </label>
    </div>
    <div class="flex flex-wrap gap-3">
      <Button aria-busy={mappingForm.pending} disabled={mappingForm.pending} variant="primary">
        {mappingForm.pending ? "Checking..." : "Next: check the rows"}
      </Button>
      <Button href={resolve("/a/[account=integer]/import", { account })}>
        Choose another file
      </Button>
    </div>
  </form>
</Card>

{#snippet columnSelect(name: string, label: string, optional: boolean)}
  <label>
    <span class="field-label">{label}</span>
    <select class="input w-full" {name} value={columnValue(mapping, name, optional)}>
      {#if optional}<option value="">None</option>{/if}
      {#each preview.columns ?? [] as column, index (index)}
        <option value={column}>{column}</option>
      {/each}
    </select>
  </label>
{/snippet}
