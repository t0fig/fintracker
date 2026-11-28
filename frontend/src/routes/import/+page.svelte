<script lang="ts">
  import type { ActionData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { DATE_FORMATS, SEPARATORS, type BankMapping } from "#lib/utils/bankImport.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { form }: { form: ActionData } = $props();

  let encrypted = $state(false);
  const importing = createForm();
  const previewing = createForm();
  const banking = createForm();

  const bank = $derived(form && "bank" in form ? form.bank : undefined);
  const mapping: BankMapping = $derived(bank?.mapping ?? {});

  const checkSize = (event: Event & { currentTarget: HTMLInputElement }) => {
    const input = event.currentTarget;
    const tooLarge = (input.files?.[0]?.size ?? 0) > MAX_UPLOAD_BYTES;
    input.setCustomValidity(tooLarge ? "The file is larger than 1 MB." : "");
  };

  const columnFields = [
    { name: "date_column", label: "Date", optional: false },
    { name: "payee_column", label: "Payee", optional: false },
    { name: "memo_column", label: "Memo", optional: true },
    { name: "amount_column", label: "Amount, signed", optional: true },
    { name: "debit_column", label: "Or: money out", optional: true },
    { name: "credit_column", label: "And: money in", optional: true }
  ] as const;
</script>

<svelte:head>
  <title>Import · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader
    description="Bring in your bank's statement, or a file exported from Fintracker."
    title="Import"
  />
  <Alerts {form} />

  <Card aria-labelledby="bank-heading">
    <h2 id="bank-heading">Bank statement</h2>
    {#if !bank}
      <p class="mt-1 text-muted">
        A CSV from your bank, at most 1 MB. You check the columns before anything is added; rows
        already in the account are skipped, and payees you have categorised before keep their
        category.
      </p>
      <form
        action="?/preview"
        class="mt-4 flex flex-wrap items-end gap-4"
        enctype="multipart/form-data"
        method="post"
        use:enhance={previewing.enhance}
      >
        <label class="min-w-64 flex-1">
          <span class="field-label">Statement file</span>
          <input
            accept=".csv,text/csv,text/plain"
            class="input w-full"
            name="file"
            onchange={checkSize}
            required
            type="file"
          />
        </label>
        <Button aria-busy={previewing.pending} disabled={previewing.pending} variant="primary">
          {previewing.pending ? "Reading..." : "Preview"}
        </Button>
      </form>
    {:else}
      <p class="mt-1 text-muted">
        {bank.preview.total} rows found. Match the columns, then import.
      </p>
      <div class="mt-4 overflow-x-auto rounded-card border border-line">
        <table class="data-table text-left">
          <caption class="sr-only">First rows of the statement</caption>
          <thead>
            <tr>
              {#each bank.preview.columns ?? [] as column, index (index)}
                <th scope="col">{column}</th>
              {/each}
            </tr>
          </thead>
          <tbody>
            {#each bank.preview.rows ?? [] as row, index (index)}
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
        action="?/bank"
        class="mt-4 flex flex-col gap-4"
        method="post"
        use:enhance={banking.enhance}
      >
        <textarea hidden name="content">{bank.content}</textarea>
        <div class="grid gap-4 sm:grid-cols-3">
          {#each columnFields as field (field.name)}
            <label>
              <span class="field-label">{field.label}</span>
              <select class="input w-full" name={field.name} value={mapping[field.name] ?? ""}>
                {#if field.optional}<option value="">None</option>{/if}
                {#each bank.preview.columns ?? [] as column, index (index)}
                  <option value={column}>{column}</option>
                {/each}
              </select>
            </label>
          {/each}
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
          <label class="flex items-center gap-2">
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
        <div class="flex gap-3">
          <Button aria-busy={banking.pending} disabled={banking.pending} variant="primary">
            {banking.pending ? "Importing..." : `Import ${bank.preview.total} rows`}
          </Button>
          <Button href={resolve("/import")}>Choose another file</Button>
        </div>
      </form>
    {/if}
  </Card>

  <Card aria-labelledby="fintracker-heading">
    <h2 id="fintracker-heading">Fintracker export</h2>
    <p class="mt-1 text-muted">
      A CSV exported from Fintracker, old or new format. Unknown category names become new
      categories.
    </p>
    <form
      action="?/fintracker"
      class="mt-4 flex flex-col gap-4"
      enctype="multipart/form-data"
      method="post"
      use:enhance={importing.enhance}
    >
      <label>
        <span class="field-label">CSV file, at most 1 MB</span>
        <input
          accept=".csv,text/csv"
          class="input w-full"
          name="file"
          onchange={checkSize}
          required
          type="file"
        />
      </label>
      <Toggle bind:checked={encrypted} label="File is encrypted" name="encrypted" />
      {#if encrypted}
        <label>
          <span class="field-label">Import password</span>
          <input autocomplete="off" class="input w-64" name="password" required type="password" />
        </label>
      {/if}
      <div class="flex gap-3">
        <Button aria-busy={importing.pending} disabled={importing.pending}>
          {importing.pending ? "Importing..." : "Import CSV data"}
        </Button>
        <Button href={resolve("/transactions")}>Go to transactions</Button>
      </div>
    </form>
  </Card>
</div>
