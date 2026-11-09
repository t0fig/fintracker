<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import {
    Autocomplete,
    type AutocompleteOption,
    InputChip,
    type PaginationSettings,
    Paginator,
    RadioGroup,
    RadioItem,
    SlideToggle
  } from "@skeletonlabs/skeleton";
  import { enhance } from "$app/forms";
  import type { Transaction } from "$lib/api";

  export let data: PageData;
  export let form: ActionData;
  let transactions: Transaction[] = [];
  $: {
    if (form?.filteredTransactions) {
      transactions = form.filteredTransactions;
    } else {
      transactions = data.transactions || [];
    }
    paginationSettings.size = transactions.length;
  }

  let paginationSettings: PaginationSettings = {
    page: 0,
    limit: 5,
    size: transactions.length,
    amounts: [1, 2, 5, 10]
  };
  $: {
    if (
      paginationSettings.page < 0 ||
      paginationSettings.page * paginationSettings.limit > paginationSettings.size
    ) {
      paginationSettings.page = 0;
    }
    if (paginationSettings.limit < 1) {
      paginationSettings.limit = 1;
    }
    if (paginationSettings.size < 0) {
      paginationSettings.size = 0;
    }
  }
  $: paginatedSource = transactions.slice(
    paginationSettings.page * paginationSettings.limit,
    paginationSettings.page * paginationSettings.limit + paginationSettings.limit
  );
  let category: number = 2;
  let inputChip: InputChip;
  let inputTag = "";
  let inputTagList: string[] = [];
  let tagOptions: AutocompleteOption<string>[] =
    data?.tags?.map((tag) => ({
      label: tag.name,
      value: tag.name
    })) || [];
  let tagWhiteList: string[] = data?.tags?.map((tag) => tag.name) || [];
  let csvExportEncrypted: boolean = false;
  let csvImportEncrypted: boolean = false;

  function onTagSelection(event: CustomEvent<AutocompleteOption<string>>): void {
    inputChip.addChip(event.detail.label);
  }

  $: if (form?.reset) {
    category = 2;
    form.reset = false;
  }
</script>

<div class="table-container">
  <table class="table table-hover mb-3 text-center">
    <thead>
      <tr>
        <th class="text-center">Name</th>
        <th class="text-center">Category</th>
        <th class="text-center">Amount</th>
        <th class="text-center">Date</th>
        <th class="text-center">Tags</th>
        <th class="text-center">Description</th>
        <th class="flex justify-center">
          <form action="?/add" method="post" use:enhance>
            <button class="btn rounded-2xl variant-filled-primary" type="submit">Add</button>
          </form>
        </th>
        <th></th>
      </tr>
    </thead>
    <tbody class="font-bold">
      {#each paginatedSource as row (row.id)}
        <tr>
          <td>{row.name}</td>
          <td>{row.category === 0 ? "INCOME" : "EXPENSE"}</td>
          <td>{row.amount}</td>
          <td>{row.date}</td>
          <td>
            {#each row.tags || [] as tag}
              <span class="badge variant-filled-primary ml-0.5">{tag}</span>
            {/each}
          </td>
          <td>{row.description}</td>
          <th>
            <form method="POST" action="?/modify" use:enhance>
              <input type="hidden" name="id" bind:value={row.id} />
              <button class="btn-sm rounded-2xl variant-filled-primary" type="submit">Modify</button
              >
            </form>
          </th>
          <th>
            <form method="POST" action="?/remove" use:enhance>
              <input type="hidden" name="id" bind:value={row.id} />
              <button class="btn-sm rounded-2xl variant-filled-primary" type="submit">ㄨ</button>
            </form>
          </th>
        </tr>
      {/each}
    </tbody>
  </table>
</div>

<Paginator
  bind:settings={paginationSettings}
  class="p-3"
  showFirstLastButtons={true}
  showPreviousNextButtons={true}
/>
<div class="bg-surface-100-800-token m-3 p-6 rounded-2xl">
  <form action="?/filter" method="post" use:enhance>
    <div class="flex flex-col">
      <div class="flex justify-center flex-wrap">
        <div class="flex flex-col mt-2">
          <button class="btn variant-filled-primary mb-3 w-35" type="submit">Filter</button>
          <button class="btn variant-filled-primary mb-3 w-35" formaction="?/reset" type="submit">
            Reset
          </button>
          <button
            class="btn variant-filled-primary mb-3 w-45"
            formaction="transactions/pdf"
            formmethod="get"
            type="submit"
            >Generate PDF report
          </button>
        </div>
        <div class="ml-8 mr-8">
          <label class="label">
            <span>Start date</span>
            <br />
            <input class="input w-40 mt-2" name="start" type="date" />
          </label>
          <label class="label">
            <span>End date</span>
            <br />
            <input class="input w-40 mt-2" name="end" type="date" />
          </label>
        </div>
        <div class="ml-8 mr-8">
          <label class="label">
            <span>Minimum amount</span>
            <br />
            <input class="input w-40 mt-2" name="min" type="number" />
          </label>
          <label class="label">
            <span>Maximum amount</span>
            <br />
            <input class="input w-40 mt-2" name="max" type="number" />
          </label>
        </div>
        <label class="label ml-8 mr-8" for="category">
          <span>Category</span>
          <br />
          <div class="mt-2">
            <RadioGroup
              active="variant-filled-primary"
              flexDirection="flex-col"
              hover="hover:variant-soft-primary"
            >
              <RadioItem bind:group={category} name="category" value={2}>Any</RadioItem>
              <RadioItem bind:group={category} name="category" value={0}>Income</RadioItem>
              <RadioItem bind:group={category} name="category" value={1}>Expense</RadioItem>
            </RadioGroup>
          </div>
        </label>
        <label class="label ml-8 mr-8" for="tags">
          <span>Tags</span>
          <br />
          <div class="mt-2">
            <InputChip
              bind:input={inputTag}
              bind:this={inputChip}
              bind:value={inputTagList}
              name="tags"
              whitelist={tagWhiteList}
            />
            <div class="card w-full max-w-sm max-h-32 p-4 overflow-y-auto" tabindex="-1">
              <Autocomplete
                bind:input={inputTag}
                denylist={inputTagList}
                on:selection={onTagSelection}
                options={tagOptions}
              />
            </div>
          </div>
        </label>
      </div>
      <div class="flex justify-center mb-4 mt-2">
        <div
          class="flex items-center rounded-2xl bg-surface-300-600-token h-40 lg:h-20 ml-8 mr-8 p-3 flex-wrap w-3/5"
        >
          <input hidden name="encrypted" type="text" value={csvExportEncrypted} />
          <button
            class="btn variant-filled-primary w-35 mr-6 ml-3"
            formaction="transactions/csv"
            formmethod="get"
            type="submit"
            >Export CSV data
          </button>
          <SlideToggle
            active="bg-primary-500"
            bind:checked={csvExportEncrypted}
            class="w-48"
            name="encryptedToggle"
            size="lg"
          >
            {#if csvExportEncrypted}
              <span>Encrypted</span>
            {:else}
              <span>Unencrypted</span>
            {/if}
          </SlideToggle>
          {#if csvExportEncrypted}
            <input
              class="input w-40"
              type="password"
              name="password"
              placeholder="Password"
              required
            />
          {/if}
        </div>
      </div>
    </div>
  </form>
  <div class="flex flex-col">
    <form action="?/csvImport" enctype="multipart/form-data" method="post">
      <div class="flex justify-center">
        <div
          class="flex items-center rounded-2xl bg-surface-300-600-token h-40 lg:h-20 ml-8 mr-8 p-3 flex-wrap w-3/4"
        >
          <input hidden name="encrypted" type="text" value={csvImportEncrypted} />
          <button class="btn variant-filled-primary w-35 mr-6 ml-3" type="submit"
            >Import CSV data
          </button>
          <input class="input w-60 mr-6" name="file" type="file" />
          <SlideToggle
            active="bg-primary-500"
            bind:checked={csvImportEncrypted}
            class="w-48"
            name="encryptedToggle"
            size="lg"
          >
            {#if csvImportEncrypted}
              <span>Encrypted</span>
            {:else}
              <span>Unencrypted</span>
            {/if}
          </SlideToggle>
          {#if csvImportEncrypted}
            <input
              class="input w-40"
              type="password"
              name="password"
              placeholder="Password"
              required
            />
          {/if}
        </div>
      </div>
    </form>
  </div>
</div>
{#if form?.errorMsg}
  <div class="bg-error-50-900-token rounded-2xl p-3 text-center mb-1">
    {form.errorMsg}
  </div>
{/if}
{#if data?.errorMsg}
  <div class="bg-error-50-900-token rounded-2xl p-3 text-center">
    {data.errorMsg}
  </div>
{/if}
