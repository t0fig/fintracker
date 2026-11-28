<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { Receipt, X } from "@lucide/svelte";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import PageLinks from "#lib/components/PageLinks.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import Chip from "#lib/ui/Chip.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { formatDate } from "#lib/utils/dates.ts";
  import { filterQuery, PAGE_SIZES } from "#lib/utils/filters.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const currency = $derived(page.data.currentAccount?.currency ?? "USD");
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));

  const notice = savedNotice({ added: "Transaction added.", modified: "Transaction saved." });
  const messages = $derived(
    form ?? (data.filterError ? { errorMsg: data.filterError } : undefined) ?? notice
  );

  const knownTags = $derived(data.tags.map((tag) => tag.name));
  const query = $derived(filterQuery(data.filter));
  const pageHref = (target: number) => {
    const params = filterQuery(data.filter);
    params.set("size", String(data.size));
    if (target > 1) params.set("page", String(target));
    return `${resolve("/transactions")}?${params}`;
  };

  let exportEncrypted = $state(false);
  let importEncrypted = $state(false);

  const removing = createForm();
  const importing = createForm();
</script>

<svelte:head>
  <title>Transactions · Fintracker</title>
</svelte:head>

{#snippet filterInputs()}
  {#each ["start", "end", "min", "max", "type", "q"] as const as key (key)}
    {#if data.filter[key]}
      <input name={key} type="hidden" value={data.filter[key]} />
    {/if}
  {/each}
  {#each data.filter.category_id as id (id)}
    <input name="category_id" type="hidden" value={id} />
  {/each}
  {#each data.filter.tags as tag (tag)}
    <input name="tags" type="hidden" value={tag} />
  {/each}
{/snippet}

<div class="flex flex-col gap-4 p-4">
  <PageHeader title="Transactions">
    {#snippet actions()}
      <Button href={resolve("/transactions/add")} variant="primary">Add</Button>
    {/snippet}
  </PageHeader>
  <Alerts form={messages} />

  <section aria-labelledby="filter-heading" class="card">
    <h2 class="mb-4" id="filter-heading">Filter</h2>
    <form action={resolve("/transactions")} method="get">
      <input name="size" type="hidden" value={data.size} />
      {#key page.url.search}
        <div class="flex flex-wrap items-start gap-8">
          <div class="flex flex-col gap-2">
            <label>
              <span class="field-label">Start date</span>
              <input class="input w-40" name="start" type="date" value={data.filter.start} />
            </label>
            <label>
              <span class="field-label">End date</span>
              <input class="input w-40" name="end" type="date" value={data.filter.end} />
            </label>
          </div>
          <div class="flex flex-col gap-2">
            <label>
              <span class="field-label">Minimum amount</span>
              <input
                class="input w-40"
                min="0"
                name="min"
                step="0.01"
                type="number"
                value={data.filter.min}
              />
            </label>
            <label>
              <span class="field-label">Maximum amount</span>
              <input
                class="input w-40"
                min="0"
                name="max"
                step="0.01"
                type="number"
                value={data.filter.max}
              />
            </label>
          </div>
          <RadioGroup
            legend="Type"
            name="type"
            options={[
              { value: "", label: "Any" },
              { value: "income", label: TYPE_LABELS.income },
              { value: "expense", label: TYPE_LABELS.expense }
            ]}
            value={data.filter.type}
          />
          <TagInput
            label="Tags"
            name="tags"
            onlySuggestions
            suggestions={knownTags}
            value={[...data.filter.tags]}
          />
        </div>
      {/key}
      <div class="mt-4 flex gap-3">
        <Button variant="primary">Filter</Button>
        <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved, plus a query -->
        <Button href={resolve("/transactions") + `?size=${data.size}`}>Reset</Button>
      </div>
    </form>
  </section>

  <!-- relative: keeps the sr-only header text inside the scroll container. -->
  <div class="card relative overflow-x-auto">
    <table class="data-table">
      <caption class="sr-only">Transactions</caption>
      <thead>
        <tr>
          <th scope="col">Payee</th>
          <th scope="col">Category</th>
          <th scope="col">Type</th>
          <th scope="col">Amount</th>
          <th scope="col">Date</th>
          <th scope="col">Tags</th>
          <th scope="col">Memo</th>
          <th scope="col"><span class="sr-only">Actions</span></th>
        </tr>
      </thead>
      <tbody>
        {#each data.transactions as row (row.id)}
          <tr>
            <td>{row.payee}</td>
            <td>
              {#if row.category_id !== null && categoryById.get(row.category_id)}
                {@const category = categoryById.get(row.category_id)}
                <span class="inline-flex items-center gap-2">
                  <CategoryIcon {category} size="sm" />
                  {category?.name}
                </span>
              {:else}
                <span class="text-muted">Uncategorised</span>
              {/if}
            </td>
            <td>{TYPE_LABELS[row.type]}</td>
            <td>
              <Amount amount={row.amount} {currency} type={row.type} />
            </td>
            <td class="whitespace-nowrap">{formatDate(row.date)}</td>
            <td>
              {#each row.tags as tag (tag)}
                <Chip class="ml-0.5">{tag}</Chip>
              {/each}
            </td>
            <td>{row.memo}</td>
            <td>
              <div class="flex justify-center gap-2">
                <Button
                  aria-label="Modify {row.payee}"
                  href={resolve("/transactions/modify/[id=integer]", { id: String(row.id) })}
                  size="sm"
                >
                  Modify
                </Button>
                <form
                  action="?/remove"
                  data-confirm="Delete the transaction {row.payee}?"
                  method="POST"
                  use:enhance={removing.enhance}
                >
                  <input name="id" type="hidden" value={row.id} />
                  <IconButton
                    disabled={removing.pending}
                    icon={X}
                    label="Delete {row.payee}"
                    size="sm"
                  />
                </form>
              </div>
            </td>
          </tr>
        {:else}
          <tr>
            <td colspan="8">
              <EmptyState
                description="Add one, import a CSV file, or change the filter."
                icon={Receipt}
                title="No transactions"
              />
            </td>
          </tr>
        {/each}
      </tbody>
    </table>
  </div>

  <div class="flex flex-wrap items-center justify-center gap-4">
    <PageLinks hrefFor={pageHref} page={data.page} size={data.size} total={data.total} />
    <form action={resolve("/transactions")} class="flex items-center gap-2 text-sm" method="get">
      {@render filterInputs()}
      <label class="flex items-center gap-2">
        Per page
        <select
          class="input py-1"
          name="size"
          onchange={(event) => event.currentTarget.form?.requestSubmit()}
          value={data.size}
        >
          {#each PAGE_SIZES as option (option)}
            <option value={option}>{option}</option>
          {/each}
        </select>
      </label>
      <noscript><Button size="sm">Apply</Button></noscript>
    </form>
  </div>

  <section aria-labelledby="export-heading" class="card flex flex-col gap-4">
    <div>
      <h2 id="export-heading">Export and import</h2>
      <p class="text-sm text-muted">Exports contain the transactions the filter selects.</p>
    </div>
    <div class="flex flex-wrap items-center gap-4 rounded-card bg-subtle p-3">
      <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved, plus a query -->
      <Button href={resolve("/transactions/pdf") + `?${query}`}>Generate PDF report</Button>
      <form
        action={resolve("/transactions/csv")}
        class="flex flex-wrap items-center gap-4"
        method="post"
      >
        {@render filterInputs()}
        <Button>Export CSV data</Button>
        <Toggle bind:checked={exportEncrypted} label="Encrypt export" name="encrypted" />
        {#if exportEncrypted}
          <label>
            <span class="sr-only">Export password</span>
            <input
              autocomplete="new-password"
              class="input w-40"
              name="password"
              placeholder="Password"
              required
              type="password"
            />
          </label>
        {/if}
      </form>
    </div>

    <form
      action="?/csvImport"
      class="flex flex-wrap items-center gap-4 rounded-card bg-subtle p-3"
      enctype="multipart/form-data"
      method="post"
      use:enhance={importing.enhance}
    >
      <label>
        <span class="sr-only">CSV file</span>
        <input
          accept=".csv,text/csv"
          class="input w-64"
          name="file"
          onchange={(event) => {
            const input = event.currentTarget;
            const tooLarge = (input.files?.[0]?.size ?? 0) > MAX_UPLOAD_BYTES;
            input.setCustomValidity(tooLarge ? "The file is larger than 1 MB." : "");
          }}
          required
          type="file"
        />
      </label>
      <Toggle bind:checked={importEncrypted} label="File is encrypted" name="encrypted" />
      {#if importEncrypted}
        <label>
          <span class="sr-only">Import password</span>
          <input
            autocomplete="off"
            class="input w-40"
            name="password"
            placeholder="Password"
            required
            type="password"
          />
        </label>
      {/if}
      <Button aria-busy={importing.pending} disabled={importing.pending}>
        {importing.pending ? "Importing..." : "Import CSV data"}
      </Button>
    </form>
  </section>
</div>
