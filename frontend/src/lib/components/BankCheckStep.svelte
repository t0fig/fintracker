<script lang="ts">
  import { enhance } from "$app/forms";
  import type { Category } from "#lib/api.ts";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import {
    amountMode,
    carriedFields,
    checkSummary,
    importLabel,
    NO_CATEGORY,
    rowStatus,
    rowSummary,
    skippedLine,
    type BankCheck,
    type BankMapping
  } from "#lib/utils/bankImport.ts";
  import { formatDate } from "#lib/utils/dates.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let {
    content,
    mapping,
    check,
    categories,
    currency
  }: {
    content: string;
    mapping: BankMapping;
    check: BankCheck;
    categories: Category[];
    currency: string;
  } = $props();

  const checkForm = createForm();
  const mappingForm = createForm();
  const categoryById = $derived(new Map(categories.map((c) => [c.id, c])));
  const rows = $derived(check.rows ?? []);
  const skipped = $derived(check.skipped ?? []);
  const categoryOf = (id: number | null | undefined) =>
    id == null ? undefined : categoryById.get(id);
</script>

<Card aria-labelledby="check-heading" class="p-0">
  <div class="p-4">
    <h2 id="check-heading">Check the rows</h2>
    <p class="mt-1 text-muted">{checkSummary(check)} Nothing is added until you import.</p>
    {#if skipped.length}
      <h3 class="mt-4 font-medium" id="skipped-heading">Skipped</h3>
      <p class="text-sm text-muted">
        Left out of the import. Fix them in the file and import it again; rows already added are
        recognized.
      </p>
      <ul aria-labelledby="skipped-heading" class="mt-2 max-h-40 overflow-auto text-sm">
        {#each skipped as row (row.line)}
          <li>{skippedLine(row)}</li>
        {/each}
      </ul>
    {/if}
  </div>
  <ul class="max-h-[28rem] overflow-auto border-y border-line sm:hidden">
    {#each rows as row, index (index)}
      {@const category = categoryOf(row.category_id)}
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
            {rowSummary(row, category?.name)}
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
          {@const category = categoryOf(row.category_id)}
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
                {category?.name ?? NO_CATEGORY}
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
                {rowStatus(row)}
              </span>
            </td>
          </tr>
        {/each}
      </tbody>
    </table>
  </div>
  <div class="flex flex-wrap gap-3 p-4">
    <form action="?/bank" method="post" use:enhance={checkForm.enhance}>
      {@render carried()}
      <Button
        aria-busy={checkForm.pending}
        disabled={checkForm.pending || !check.imported}
        variant="primary"
      >
        {importLabel(check.imported, checkForm.pending)}
      </Button>
    </form>
    <form action="?/columns" method="post" use:enhance={mappingForm.enhance}>
      {@render carried()}
      <Button>Back to columns</Button>
    </form>
  </div>
</Card>

{#snippet carried()}
  <textarea hidden name="content">{content}</textarea>
  <input name="amount_mode" type="hidden" value={amountMode(mapping)} />
  {#each carriedFields(mapping) as [name, value] (name)}
    <input {name} type="hidden" {value} />
  {/each}
{/snippet}
