<script lang="ts">
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { untrack } from "svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import {
    amountMode,
    COLUMN_SELECTS,
    columnValue,
    DATE_FORMATS,
    dateOptionLabel,
    firstDateCell,
    lineLabel,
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
  const headerForm = createForm();
  let mode = $derived(amountMode(mapping));
  let dateColumn = $state(untrack(() => mapping.date_column ?? undefined));
  let dateFormat = $state(untrack(() => mapping.date_format ?? undefined));
  let spendingText = $state(untrack(() => (mapping.spending_values ?? []).join(", ")));
  const headerRow = $derived(mapping.header_row ?? preview.lines?.[0]?.number ?? 1);
  const dateSample = $derived(
    firstDateCell(preview.rows ?? [], (preview.columns ?? []).indexOf(dateColumn ?? ""))
  );
</script>

<Card aria-labelledby="columns-heading">
  <h2 id="columns-heading">Match the columns</h2>
  <p class="mt-1 text-muted">
    {preview.total} rows found. The first ones are shown as they are in the file.
  </p>
  {#if preview.saved}
    <form
      action="?/header"
      class="mt-4 flex flex-wrap items-center gap-3 rounded-card border border-line px-3 py-2"
      method="post"
      use:enhance={headerForm.enhance}
    >
      <p class="flex-1" id="saved-setup">
        Set up as in your last import of a file with these columns.
      </p>
      <textarea hidden name="content">{content}</textarea>
      <input name="separator" type="hidden" value={mapping.separator ?? ","} />
      <input name="header_row" type="hidden" value={headerRow} />
      <input name="use_saved" type="hidden" value="false" />
      <Button aria-describedby="saved-setup" disabled={headerForm.pending}>Change</Button>
    </form>
  {/if}
  <details class="mt-4 rounded-card border border-line">
    <summary class="cursor-pointer px-3 py-2">
      Column names are on line {headerRow}. <span class="text-muted">Change</span>
    </summary>
    <form
      action="?/header"
      class="border-t border-line px-3 py-2"
      method="post"
      use:enhance={headerForm.enhance}
    >
      <p class="text-sm text-muted" id="header-hint">
        Choose the line that holds the column names. Lines above it are left out.
      </p>
      <textarea hidden name="content">{content}</textarea>
      <input name="separator" type="hidden" value={mapping.separator ?? ","} />
      <ol aria-describedby="header-hint" aria-label="First lines of the file" class="mt-2">
        {#each preview.lines ?? [] as line (line.number)}
          <li>
            <button
              aria-current={line.number === headerRow ? "true" : undefined}
              class={[
                "flex w-full gap-3 rounded px-2 py-1 text-left hover:bg-subtle",
                line.number === headerRow && "bg-accent-soft text-accent-fg"
              ]}
              disabled={headerForm.pending}
              name="header_row"
              type="submit"
              value={line.number}
            >
              <span class="w-14 shrink-0 text-muted tabular-nums">Line {line.number}</span>
              <span class="min-w-0 truncate">{lineLabel(line)}</span>
            </button>
          </li>
        {/each}
      </ol>
    </form>
  </details>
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
    <input name="header_row" type="hidden" value={headerRow} />
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <label>
        <span class="field-label">Date</span>
        <select bind:value={dateColumn} class="input w-full" name="date_column">
          {#each preview.columns ?? [] as column, index (index)}
            <option value={column}>{column}</option>
          {/each}
        </select>
      </label>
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
          { value: "split", label: "Two columns, Paid out and Paid in" },
          { value: "sign", label: "One column, and a column that marks spending" }
        ]}
      />
      <div
        class="grid grid-cols-1 gap-4 group-has-[input[value=split]:checked]:hidden sm:grid-cols-3"
      >
        {@render columnSelect("amount_column", "Amount", false)}
        <span class="hidden group-has-[input[value=sign]:checked]:contents">
          {@render columnSelect("sign_column", "Marked in column", false)}
          <label>
            <span class="field-label">Values that mean spending</span>
            <input
              aria-describedby="spending-values-hint"
              bind:value={spendingText}
              class="input w-full"
              name="spending_values"
              placeholder="D, Debit"
              type="text"
            />
            <span class="text-xs text-muted" id="spending-values-hint">
              Separate them with commas. Other values are income.
            </span>
          </label>
        </span>
      </div>
      <div class="hidden gap-4 group-has-[input[value=split]:checked]:grid sm:grid-cols-3">
        {@render columnSelect("debit_column", "Paid out (debit)", true)}
        {@render columnSelect("credit_column", "Paid in (credit)", true)}
      </div>
    </fieldset>
    <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
      <label>
        <span class="field-label">Date format</span>
        <select bind:value={dateFormat} class="input w-full" name="date_format">
          {#each DATE_FORMATS as format (format.value)}
            <option value={format.value}>{dateOptionLabel(format.value, dateSample)}</option>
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
      <label
        class="flex items-center gap-2 group-has-[input[value=sign]:checked]:hidden group-has-[input[value=split]:checked]:hidden"
      >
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
