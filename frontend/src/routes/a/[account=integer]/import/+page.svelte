<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import type { SubmitFunction } from "$app/forms";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import {
    amountMode,
    checkSummary,
    DATE_FORMATS,
    SEPARATORS,
    uncategorisedNote,
    type BankMapping
  } from "#lib/utils/bankImport.ts";
  import { formatDate } from "#lib/utils/dates.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  let encrypted = $state(false);
  const importing = createForm();
  const previewing = createForm();
  const mappingForm = createForm();
  const checkForm = createForm();

  const bank = $derived(form && "bank" in form ? form.bank : undefined);
  const imported = $derived(form && "imported" in form ? form.imported : undefined);
  const mapping: BankMapping = $derived(bank?.mapping ?? {});
  const step = $derived(bank?.step ?? "file");
  const currency = $derived(data.activeAccount.currency);
  const account = $derived(String(data.activeAccount.id));
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  let mode = $derived(amountMode(mapping));

  const uncategorisedNew = $derived(
    imported ? (imported.imported ?? 0) - (imported.categorised ?? 0) : 0
  );
  const currentStep = $derived(imported ? "done" : step);

  let sizeErrors: Record<string, string | undefined> = $state({});

  const checkSize = (event: Event & { currentTarget: HTMLInputElement }) => {
    const input = event.currentTarget;
    const tooLarge = (input.files?.[0]?.size ?? 0) > MAX_UPLOAD_BYTES;
    const message = tooLarge ? "The file is larger than 1 MB." : "";
    input.setCustomValidity(message);
    sizeErrors[input.id] = message || undefined;
  };

  const guarded =
    (inputId: string, inner: SubmitFunction): SubmitFunction =>
    (input) => {
      if (sizeErrors[inputId]) {
        input.cancel();
        document.getElementById(inputId)?.focus();
        return;
      }
      return inner(input);
    };

  const steps = [
    { id: "file", label: "File" },
    { id: "columns", label: "Columns" },
    { id: "check", label: "Check" },
    { id: "done", label: "Done" }
  ] as const;
  const STATUS = {
    new: "New",
    duplicate: "Already in the account",
    zero: "Zero amount"
  } as const;

  const columnSelects = [
    { name: "date_column", label: "Date", optional: false },
    { name: "payee_column", label: "Name", optional: false },
    { name: "memo_column", label: "Note", optional: true }
  ] as const;
</script>

<svelte:head>
  <title>Import · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader description="Bring in your bank's statement as a CSV file." title="Import" />

  <ol aria-label="Steps" class="flex flex-wrap gap-2 text-sm">
    {#each steps as item, index (item.id)}
      <li
        aria-current={item.id === currentStep ? "step" : undefined}
        class="flex items-center gap-2 rounded-full border border-line px-3 py-1 text-muted aria-[current]:border-accent aria-[current]:bg-accent-soft aria-[current]:font-semibold aria-[current]:text-accent-fg"
      >
        <span aria-hidden="true">{index + 1}</span>
        {item.label}
      </li>
    {/each}
  </ol>

  <Alerts {form} />
  {#if imported}
    <Card class="flex flex-col gap-3">
      <h2>Imported</h2>
      <p>{form && "summary" in form ? form.summary : ""}</p>
      <p class="text-muted">
        {uncategorisedNote(imported.imported ?? 0, uncategorisedNew)}
      </p>
      <div class="flex flex-wrap gap-3">
        {#if uncategorisedNew > 0}
          <Button
            href="{resolve('/a/[account=integer]/transactions', {
              account
            })}?month=all&category_id=none&select=1"
            variant="primary"
          >
            Review them
          </Button>
        {/if}
        <Button href={resolve("/a/[account=integer]/transactions", { account })}>
          See transactions
        </Button>
        <Button href={resolve("/a/[account=integer]/import", { account })} variant="ghost">
          Import another file
        </Button>
      </div>
    </Card>
  {:else if step === "file"}
    <Card aria-labelledby="bank-heading">
      <h2 id="bank-heading">Bank statement</h2>
      <p class="mt-1 text-muted">
        A CSV of at most 1 MB from your bank's website. You match the columns and check every row
        before anything is added. Rows already in the account are skipped, and names you have
        categorized before keep their category.
      </p>
      <form
        action="?/preview"
        class="mt-4 flex flex-wrap items-end gap-4"
        enctype="multipart/form-data"
        method="post"
        use:enhance={guarded("bank-file", previewing.enhance)}
      >
        <label class="min-w-64 flex-1">
          <span class="field-label">Statement file</span>
          <input
            accept=".csv,text/csv,text/plain"
            aria-describedby={sizeErrors["bank-file"] ? "bank-file-error" : undefined}
            aria-invalid={Boolean(sizeErrors["bank-file"])}
            class="input file-input w-full"
            id="bank-file"
            name="file"
            onchange={checkSize}
            required
            type="file"
          />
          <FieldMessage id="bank-file-error" message={sizeErrors["bank-file"]} />
        </label>
        <Button aria-busy={previewing.pending} disabled={previewing.pending} variant="primary">
          {previewing.pending ? "Reading..." : "Next: columns"}
        </Button>
      </form>
    </Card>
  {:else if bank?.step === "columns"}
    <Card aria-labelledby="columns-heading">
      <h2 id="columns-heading">Match the columns</h2>
      <p class="mt-1 text-muted">
        {bank.preview.total} rows found. The first ones are shown as they are in the file.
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
        action="?/check"
        class="group mt-5 flex flex-col gap-5"
        method="post"
        use:enhance={mappingForm.enhance}
      >
        <textarea hidden name="content">{bank.content}</textarea>
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
          {#each columnSelects as field (field.name)}
            {@render columnSelect(field.name, field.label, field.optional, bank.preview.columns)}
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
            {@render columnSelect("amount_column", "Amount", false, bank.preview.columns)}
          </div>
          <div class="hidden gap-4 group-has-[input[value=split]:checked]:grid sm:grid-cols-3">
            {@render columnSelect("debit_column", "Paid out (debit)", true, bank.preview.columns)}
            {@render columnSelect("credit_column", "Paid in (credit)", true, bank.preview.columns)}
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
  {:else if bank?.step === "check"}
    {@const rows = bank.check.rows ?? []}
    <Card aria-labelledby="check-heading" class="p-0">
      <div class="p-4">
        <h2 id="check-heading">Check the rows</h2>
        <p class="mt-1 text-muted">{checkSummary(bank.check)} Nothing is added until you import.</p>
      </div>
      <ul class="max-h-[28rem] overflow-auto border-y border-line sm:hidden">
        {#each rows as row, index (index)}
          {@const category =
            row.category_id == null ? undefined : categoryById.get(row.category_id)}
          <li
            class={[
              "flex items-start gap-3 border-b border-line px-4 py-2 last:border-b-0",
              row.status !== "new" && "text-muted"
            ]}
          >
            <CategoryIcon {category} size="sm" />
            <span class="min-w-0 flex-1">
              <span class="block truncate font-medium">{row.payee}</span>
              <span class="block truncate text-xs text-muted">
                {[
                  formatDate(row.date),
                  category?.name ?? "No category yet",
                  STATUS[row.status ?? "new"]
                ].join(" · ")}
              </span>
            </span>
            <Amount amount={row.amount ?? 0} {currency} type={row.type} />
          </li>
        {/each}
      </ul>
      <div class="hidden max-h-[28rem] overflow-auto border-y border-line sm:block">
        <table class="data-table text-left">
          <caption class="sr-only">Rows as they will be imported</caption>
          <thead class="sticky top-0 bg-surface">
            <tr>
              <th scope="col">Date</th>
              <th scope="col">Name</th>
              <th scope="col">Category</th>
              <th class="text-right" scope="col">Amount</th>
              <th scope="col">Status</th>
            </tr>
          </thead>
          <tbody>
            {#each rows as row, index (index)}
              {@const category =
                row.category_id == null ? undefined : categoryById.get(row.category_id)}
              <tr class={[row.status !== "new" && "text-muted"]}>
                <td class="whitespace-nowrap tabular-nums">{formatDate(row.date)}</td>
                <td>
                  <span class="block max-w-80 font-medium [overflow-wrap:anywhere]">
                    {row.payee}
                  </span>
                  {#if row.memo}<span class="block text-xs text-muted">{row.memo}</span>{/if}
                </td>
                <td>
                  <span class="flex items-center gap-2 whitespace-nowrap">
                    <CategoryIcon {category} size="sm" />
                    {category?.name ?? "No category yet"}
                  </span>
                </td>
                <td class="text-right whitespace-nowrap">
                  <Amount amount={row.amount ?? 0} {currency} type={row.type} />
                </td>
                <td class="whitespace-nowrap">
                  <span
                    class={[
                      "rounded-full px-2 py-0.5 text-xs font-medium",
                      row.status === "new" ? "bg-accent-soft text-accent-fg" : "bg-subtle"
                    ]}
                  >
                    {STATUS[row.status ?? "new"]}
                  </span>
                </td>
              </tr>
            {/each}
          </tbody>
        </table>
      </div>
      <div class="flex flex-wrap gap-3 p-4">
        <form action="?/bank" method="post" use:enhance={checkForm.enhance}>
          {@render carried(bank.content, bank.mapping)}
          <Button
            aria-busy={checkForm.pending}
            disabled={checkForm.pending || !bank.check.imported}
            variant="primary"
          >
            {checkForm.pending
              ? "Importing..."
              : bank.check.imported === 1
                ? "Import 1 transaction"
                : `Import ${bank.check.imported} transactions`}
          </Button>
        </form>
        <form action="?/columns" method="post" use:enhance={mappingForm.enhance}>
          {@render carried(bank.content, bank.mapping)}
          <Button>Back to columns</Button>
        </form>
      </div>
    </Card>
  {/if}

  {#if step === "file" && !imported}
    <Card aria-labelledby="fintracker-heading">
      <h2 id="fintracker-heading">Restore a Fintracker export</h2>
      <p class="mt-1 text-muted">
        A CSV exported from Fintracker, old or new format. Unknown category names become new
        categories.
      </p>
      <form
        action="?/fintracker"
        class="mt-4 flex flex-col gap-4"
        enctype="multipart/form-data"
        method="post"
        use:enhance={guarded("fintracker-file", importing.enhance)}
      >
        <label>
          <span class="field-label">CSV file, at most 1 MB</span>
          <input
            accept=".csv,text/csv"
            aria-describedby={sizeErrors["fintracker-file"] ? "fintracker-file-error" : undefined}
            aria-invalid={Boolean(sizeErrors["fintracker-file"])}
            class="input file-input w-full"
            id="fintracker-file"
            name="file"
            onchange={checkSize}
            required
            type="file"
          />
          <FieldMessage id="fintracker-file-error" message={sizeErrors["fintracker-file"]} />
        </label>
        <Toggle bind:checked={encrypted} label="File is encrypted" name="encrypted" />
        {#if encrypted}
          <label>
            <span class="field-label">Import password</span>
            <input autocomplete="off" class="input w-64" name="password" required type="password" />
          </label>
        {/if}
        <div>
          <Button aria-busy={importing.pending} disabled={importing.pending}>
            {importing.pending ? "Restoring..." : "Restore"}
          </Button>
        </div>
      </form>
    </Card>
  {/if}
</div>

{#snippet columnSelect(name: string, label: string, optional: boolean, columns?: string[])}
  <label>
    <span class="field-label">{label}</span>
    <select
      class="input w-full"
      {name}
      value={(mapping as Record<string, unknown>)[name] ?? (optional ? "" : undefined)}
    >
      {#if optional}<option value="">None</option>{/if}
      {#each columns ?? [] as column, index (index)}
        <option value={column}>{column}</option>
      {/each}
    </select>
  </label>
{/snippet}

{#snippet carried(content: string, carriedMapping: BankMapping)}
  <textarea hidden name="content">{content}</textarea>
  <input name="amount_mode" type="hidden" value={amountMode(carriedMapping)} />
  {#each Object.entries(carriedMapping) as [key, value] (key)}
    {#if typeof value === "boolean"}
      {#if value}<input name={key} type="hidden" value="true" />{/if}
    {:else if value != null}
      <input name={key} type="hidden" value={String(value)} />
    {/if}
  {/each}
{/snippet}
