<script lang="ts">
  import { untrack } from "svelte";
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import type { Category } from "#lib/api.ts";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import Paginator from "#lib/components/Paginator.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import { formatDate } from "#lib/utils/dates.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { CATEGORY_LABELS, signedAmount } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.ts";
  import { pageSlice } from "#lib/utils/pagination.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice({ added: "Transaction added.", modified: "Transaction saved." });

  const transactions = $derived(form?.filteredTransactions ?? data.transactions);
  const knownTags = $derived(data.tags.map((tag) => tag.name));

  let page = $state(0);
  let size = $state(5);
  const visible = $derived(pageSlice(transactions, page, size));

  let category: "" | Category = $state("");
  let filterTags: string[] = $state([]);
  let filterKey = $state(0);
  let exportEncrypted = $state(false);
  let importEncrypted = $state(false);

  const removing = createForm();
  const filtering = createForm({ reset: false, onSuccess: () => (page = 0) });
  const importing = createForm();

  $effect(() => {
    if (form?.reset) {
      category = "";
      filterTags = [];
      filterKey = untrack(() => filterKey) + 1;
    }
  });
</script>

<svelte:head>
  <title>Transactions · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-4">
  <div class="flex flex-wrap items-center justify-between gap-3">
    <h1 class="text-xl font-bold">Transactions</h1>
    <a class="btn btn-primary" href={resolve("/transactions/add")}>Add</a>
  </div>
  <Alerts form={form ?? notice} />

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
        {#each visible as row (row.id)}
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

  <Paginator bind:page bind:size sizes={[5, 10, 25, 50]} total={transactions.length} />

  <section aria-labelledby="filter-heading" class="panel">
    <h2 class="mb-4 text-center text-lg font-bold" id="filter-heading">Filter and export</h2>
    <form action="?/filter" method="post" use:enhance={filtering.enhance}>
      {#key filterKey}
        <div class="flex flex-wrap justify-center gap-8">
          <div class="flex flex-col gap-2">
            <button class="btn btn-primary" disabled={filtering.pending}>Filter</button>
            <button class="btn btn-ghost" disabled={filtering.pending} formaction="?/reset">
              Reset
            </button>
            <button
              class="btn btn-primary"
              formaction={resolve("/transactions/pdf")}
              formmethod="get"
            >
              Generate PDF report
            </button>
          </div>
          <div class="flex flex-col gap-2">
            <label>
              <span class="field-label">Start date</span>
              <input class="input w-40" name="start" type="date" />
            </label>
            <label>
              <span class="field-label">End date</span>
              <input class="input w-40" name="end" type="date" />
            </label>
          </div>
          <div class="flex flex-col gap-2">
            <label>
              <span class="field-label">Minimum amount</span>
              <input class="input w-40" min="0" name="min" step="0.01" type="number" />
            </label>
            <label>
              <span class="field-label">Maximum amount</span>
              <input class="input w-40" min="0" name="max" step="0.01" type="number" />
            </label>
          </div>
          <RadioGroup
            bind:value={category}
            legend="Category"
            name="category"
            options={[
              { value: "", label: "Any" },
              { value: 0, label: CATEGORY_LABELS[0] },
              { value: 1, label: CATEGORY_LABELS[1] }
            ]}
          />
          <TagInput
            bind:value={filterTags}
            label="Tags"
            name="tags"
            onlySuggestions
            suggestions={knownTags}
          />
        </div>
      {/key}
      <div
        class="mt-6 flex flex-wrap items-center justify-center gap-4 rounded-2xl bg-slate-100 p-3 dark:bg-slate-700"
      >
        <button class="btn btn-primary" formaction={resolve("/transactions/csv")} formmethod="get">
          Export CSV data
        </button>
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
      </div>
    </form>

    <form
      action="?/csvImport"
      class="mt-4 flex flex-wrap items-center justify-center gap-4 rounded-2xl bg-slate-100 p-3 dark:bg-slate-700"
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
