<script lang="ts">
  import { formatDate } from "#lib/utils/dates.ts";
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import Paginator from "#lib/components/Paginator.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import { pageSlice } from "#lib/utils/pagination.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const transactions = $derived(form?.filteredTransactions ?? data.transactions ?? []);
  const knownTags = $derived((data.tags ?? []).map((tag) => tag.name));

  let page = $state(0);
  let size = $state(5);
  const visible = $derived(pageSlice(transactions, page, size));

  let category = $state(2);
  let filterTags: string[] = $state([]);
  let exportEncrypted = $state(false);
  let importEncrypted = $state(false);

  $effect(() => {
    if (form?.reset) {
      category = 2;
      filterTags = [];
      page = 0;
    }
  });
</script>

<div class="flex flex-col gap-4 p-4">
  <div class="panel overflow-x-auto">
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
          <th scope="col" colspan="2">
            <form action="?/add" method="post" use:enhance>
              <button class="btn btn-primary btn-sm" type="submit">Add</button>
            </form>
          </th>
        </tr>
      </thead>
      <tbody>
        {#each visible as row (row.id)}
          <tr>
            <td>{row.name}</td>
            <td>{row.category === 0 ? "INCOME" : "EXPENSE"}</td>
            <td class="tabular-nums">{Number(row.amount).toFixed(2)}</td>
            <td>{formatDate(row.date)}</td>
            <td>
              {#each row.tags ?? [] as tag (tag)}
                <span class="badge ml-0.5">{tag}</span>
              {/each}
            </td>
            <td>{row.description}</td>
            <td>
              <form action="?/modify" method="POST" use:enhance>
                <input name="id" type="hidden" value={row.id} />
                <button class="btn btn-primary btn-sm" type="submit">Modify</button>
              </form>
            </td>
            <td>
              <form action="?/remove" method="POST" use:enhance>
                <input name="id" type="hidden" value={row.id} />
                <button aria-label="Delete {row.name}" class="btn btn-ghost btn-sm" type="submit">
                  ×
                </button>
              </form>
            </td>
          </tr>
        {:else}
          <tr><td colspan="8">No transactions.</td></tr>
        {/each}
      </tbody>
    </table>
  </div>

  <Paginator bind:page bind:size sizes={[5, 10, 25, 50]} total={transactions.length} />

  <section aria-label="Filter and export" class="panel">
    <form action="?/filter" method="post" use:enhance>
      <div class="flex flex-wrap justify-center gap-8">
        <div class="flex flex-col gap-2">
          <button class="btn btn-primary" type="submit">Filter</button>
          <button class="btn btn-ghost" formaction="?/reset" type="submit">Reset</button>
          <button
            class="btn btn-primary"
            formaction="transactions/pdf"
            formmethod="get"
            type="submit"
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
            { value: 2, label: "Any" },
            { value: 0, label: "Income" },
            { value: 1, label: "Expense" }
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
      <div
        class="mt-6 flex flex-wrap items-center justify-center gap-4 rounded-2xl bg-slate-100 p-3 dark:bg-slate-700"
      >
        <input name="encrypted" type="hidden" value={exportEncrypted} />
        <button
          class="btn btn-primary"
          formaction="transactions/csv"
          formmethod="get"
          type="submit"
        >
          Export CSV data
        </button>
        <Toggle
          bind:checked={exportEncrypted}
          name="encryptedToggle"
          off="Unencrypted"
          on="Encrypted"
        />
        {#if exportEncrypted}
          <label>
            <span class="sr-only">Export password</span>
            <input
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
    >
      <input name="encrypted" type="hidden" value={importEncrypted} />
      <label>
        <span class="sr-only">CSV file</span>
        <input accept=".csv,text/csv" class="input w-64" name="file" type="file" />
      </label>
      <Toggle
        bind:checked={importEncrypted}
        name="encryptedToggle"
        off="Unencrypted"
        on="Encrypted"
      />
      {#if importEncrypted}
        <label>
          <span class="sr-only">Import password</span>
          <input
            class="input w-40"
            name="password"
            placeholder="Password"
            required
            type="password"
          />
        </label>
      {/if}
      <button class="btn btn-primary" type="submit">Import CSV data</button>
    </form>
  </section>

  <Alerts {data} {form} />
</div>
