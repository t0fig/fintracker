<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import Paginator from "#lib/components/Paginator.svelte";
  import { formatDate } from "#lib/utils/dates.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { CATEGORY_LABELS, endsLabel, repeatsLabel, signedAmount } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.ts";
  import { pageSlice } from "#lib/utils/pagination.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice({
    added: "Scheduled transaction added.",
    modified: "Scheduled transaction saved."
  });
  const removing = createForm();

  let page = $state(0);
  let size = $state(5);
  const visible = $derived(pageSlice(data.repetitions, page, size));
</script>

<svelte:head>
  <title>Scheduled transactions · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-4">
  <div class="flex flex-wrap items-center justify-between gap-3">
    <h1 class="text-xl font-bold">Scheduled transactions</h1>
    <a class="btn btn-primary" href={resolve("/repetitions/add")}>Add</a>
  </div>
  <Alerts form={form ?? notice} />

  <!-- relative: keeps the sr-only header text inside the scroll container. -->
  <div class="panel relative overflow-x-auto">
    <table class="data-table">
      <caption class="sr-only">Scheduled transactions</caption>
      <thead>
        <tr>
          <th scope="col">Name</th>
          <th scope="col">Category</th>
          <th scope="col">Amount</th>
          <th scope="col">Starts</th>
          <th scope="col">Repeats</th>
          <th scope="col">Ends</th>
          <th scope="col">Has ended</th>
          <th scope="col"><span class="sr-only">Actions</span></th>
        </tr>
      </thead>
      <tbody>
        {#each visible as row (row.id)}
          <tr>
            <td>{row.transaction.name}</td>
            <td>{CATEGORY_LABELS[row.transaction.category]}</td>
            <td class="amount amount-{row.transaction.category === 0 ? 'income' : 'expense'}">
              {signedAmount(row.transaction.category, row.transaction.amount)}
            </td>
            <td>{formatDate(row.start_date)}</td>
            <td>{repeatsLabel(row.frequency)}</td>
            <td>{endsLabel(row.ending_condition)}</td>
            <td>{row.ended ? "Yes" : "No"}</td>
            <td>
              <div class="flex justify-center gap-2">
                <a
                  aria-label="View or modify {row.transaction.name}"
                  class="btn btn-primary btn-sm"
                  href={resolve("/repetitions/modify/[id=integer]", { id: String(row.id) })}
                >
                  View/Modify
                </a>
                <form
                  action="?/remove"
                  data-confirm="Delete the scheduled transaction {row.transaction
                    .name}? Transactions it already created stay."
                  method="POST"
                  use:enhance={removing.enhance}
                >
                  <input name="id" type="hidden" value={row.id} />
                  <button
                    aria-label="Delete {row.transaction.name}"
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
          <tr><td colspan="8">No scheduled transactions.</td></tr>
        {/each}
      </tbody>
    </table>
  </div>

  <Paginator bind:page bind:size total={data.repetitions.length} />
</div>
