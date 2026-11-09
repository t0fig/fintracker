<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { type PaginationSettings, Paginator } from "@skeletonlabs/skeleton";
  import { enhance } from "$app/forms";
  import type { Repetition } from "$lib/api";

  export let data: PageData;
  export let form: ActionData;
  let repetitions: Repetition[] = [];
  $: {
    repetitions = data.repetitions || [];
  }
  let paginationSettings: PaginationSettings = {
    page: 0,
    limit: 5,
    size: repetitions.length,
    amounts: [1, 2, 5, 10]
  };
  $: paginatedSource = repetitions.slice(
    paginationSettings.page * paginationSettings.limit,
    paginationSettings.page * paginationSettings.limit + paginationSettings.limit
  );
  $: paginationSettings.size = repetitions.length;
</script>

<div class="table-container">
  <table class="table table-hover mb-3 text-center">
    <thead>
      <tr>
        <th class="text-center">Name</th>
        <th class="text-center">Category</th>
        <th class="text-center">Amount</th>
        <th class="text-center">Start date</th>
        <th class="text-center">Has ended</th>
        <th class="text-center">Frequency</th>
        <th class="text-center">...</th>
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
          <td>{row.transaction.name}</td>
          <td>{row.transaction.category === 0 ? "INCOME" : "EXPENSE"}</td>
          <td>{row.transaction.amount}</td>
          <td>{row.start_date}</td>
          <td>{row.ended ? "YES" : "NO"}</td>
          <td>...</td>
          <td>...</td>
          <th>
            <form method="POST" action="?/modify" use:enhance>
              <input type="hidden" name="id" bind:value={row.id} />
              <button class="btn-sm rounded-2xl variant-filled-primary w-28" type="submit"
                >View/Modify
              </button>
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
