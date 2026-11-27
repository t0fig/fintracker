<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import type { Category } from "#lib/api.ts";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import PageLinks from "#lib/components/PageLinks.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import { formatDate } from "#lib/utils/dates.ts";
  import { filterQuery, PAGE_SIZES } from "#lib/utils/filters.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { CATEGORY_LABELS, signedAmount } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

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
  const categoryValue = (value: string): "" | Category =>
    value === "0" ? 0 : value === "1" ? 1 : "";

  let exportEncrypted = $state(false);
  let importEncrypted = $state(false);

  const removing = createForm();
  const importing = createForm();
</script>

<svelte:head>
  <title>Transactions · Fintracker</title>
</svelte:head>

{#snippet filterInputs()}
  {#each ["start", "end", "min", "max", "category"] as const as key (key)}
    {#if data.filter[key]}
      <input name={key} type="hidden" value={data.filter[key]} />
    {/if}
  {/each}
  {#each data.filter.tags as tag (tag)}
    <input name="tags" type="hidden" value={tag} />
  {/each}
{/snippet}

<div class="flex flex-col gap-4 p-4">
  <div class="flex flex-wrap items-center justify-between gap-3">
    <h1 class="text-xl font-bold">Transactions</h1>
    <a class="btn btn-primary" href={resolve("/transactions/add")}>Add</a>
  </div>
  <Alerts form={messages} />

  <section aria-labelledby="filter-heading" class="panel">
    <h2 class="mb-4 text-lg font-bold" id="filter-heading">Filter</h2>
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
            legend="Category"
            name="category"
            options={[
              { value: "", label: "Any" },
              { value: 0, label: CATEGORY_LABELS[0] },
              { value: 1, label: CATEGORY_LABELS[1] }
            ]}
            value={categoryValue(data.filter.category)}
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
        <button class="btn btn-primary">Filter</button>
        <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved, plus a query -->
        <a class="btn btn-ghost" href={resolve("/transactions") + `?size=${data.size}`}>Reset</a>
      </div>
    </form>
  </section>

  <!-- relative: keeps the sr-only header text inside the scroll container. -->
  <div class="panel relative overflow-x-auto">
    <table class="data-table">
      <caption class="sr-only">Transactions</caption>
      <thead>
        <tr>
          <th scope="col">Name</th>
          <th scope="col">Category</th>
          <th scope="col">Amount</th>
          <th scope="col">Date</th>
          <th scope="col">Tags</th>
          <th scope="col">Description</th>
          <th scope="col"><span class="sr-only">Actions</span></th>
        </tr>
      </thead>
      <tbody>
        {#each data.transactions as row (row.id)}
          <tr>
            <td>{row.name}</td>
            <td>{CATEGORY_LABELS[row.category]}</td>
            <td class="amount amount-{row.category === 0 ? 'income' : 'expense'}">
              {signedAmount(row.category, row.amount)}
            </td>
            <td class="whitespace-nowrap">{formatDate(row.date)}</td>
            <td>
              {#each row.tags ?? [] as tag (tag)}
                <span class="badge ml-0.5">{tag}</span>
              {/each}
            </td>
            <td>{row.description}</td>
            <td>
              <div class="flex justify-center gap-2">
                <a
                  aria-label="Modify {row.name}"
                  class="btn btn-primary btn-sm"
                  href={resolve("/transactions/modify/[id=integer]", { id: String(row.id) })}
                >
                  Modify
                </a>
                <form
                  action="?/remove"
                  data-confirm="Delete the transaction {row.name}?"
                  method="POST"
                  use:enhance={removing.enhance}
                >
                  <input name="id" type="hidden" value={row.id} />
                  <button
                    aria-label="Delete {row.name}"
                    class="btn btn-ghost btn-sm"
                    disabled={removing.pending}
                  >
                    ×
                  </button>
                </form>
              </div>
            </td>
          </tr>
        {:else}
          <tr><td colspan="7">No transactions.</td></tr>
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
      <noscript><button class="btn btn-ghost btn-sm">Apply</button></noscript>
    </form>
  </div>

  <section aria-labelledby="export-heading" class="panel flex flex-col gap-4">
    <div>
      <h2 class="text-lg font-bold" id="export-heading">Export and import</h2>
      <p class="text-sm text-slate-600 dark:text-slate-300">
        Exports contain the transactions the filter selects.
      </p>
    </div>
    <div class="flex flex-wrap items-center gap-4 rounded-2xl bg-slate-100 p-3 dark:bg-slate-700">
      <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved, plus a query -->
      <a class="btn btn-primary" href={resolve("/transactions/pdf") + `?${query}`}>
        Generate PDF report
      </a>
      <form
        action={resolve("/transactions/csv")}
        class="flex flex-wrap items-center gap-4"
        method="post"
      >
        {@render filterInputs()}
        <button class="btn btn-primary">Export CSV data</button>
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
      class="flex flex-wrap items-center gap-4 rounded-2xl bg-slate-100 p-3 dark:bg-slate-700"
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
      <button aria-busy={importing.pending} class="btn btn-primary" disabled={importing.pending}>
        {importing.pending ? "Importing..." : "Import CSV data"}
      </button>
    </form>
  </section>
</div>
