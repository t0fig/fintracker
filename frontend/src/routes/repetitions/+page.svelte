<script lang="ts">
  import { formatDate } from "#lib/utils/dates.ts";
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import Paginator from "#lib/components/Paginator.svelte";
  import { pageSlice } from "#lib/utils/pagination.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const repetitions = $derived(data.repetitions ?? []);
  let page = $state(0);
  let size = $state(5);
  const visible = $derived(pageSlice(repetitions, page, size));

  const units: Record<string, string> = {
    daily: "day",
    weekly: "week",
    monthly: "month",
    yearly: "year"
  };
  const every = (type?: string, value?: number) =>
    type ? `every ${value ?? 1} ${units[type] ?? type}${(value ?? 1) === 1 ? "" : "s"}` : "";
  const ends = (end: { ending_type?: string; ending_date?: string; count?: number }) =>
    end.ending_type === "count"
      ? `after ${end.count} times`
      : end.ending_type === "date"
        ? `on ${formatDate(end.ending_date)}`
        : "never";
</script>

<div class="flex flex-col gap-4 p-4">
  <div class="panel overflow-x-auto">
    <table class="data-table">
      <caption class="sr-only">Scheduled transactions</caption>
      <thead>
        <tr>
          <th scope="col">Name</th>
          <th scope="col">Category</th>
          <th scope="col">Amount</th>
          <th scope="col">Start date</th>
          <th scope="col">Repeats</th>
          <th scope="col">Ends</th>
          <th scope="col">Has ended</th>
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
            <td>{row.transaction.name}</td>
            <td>{row.transaction.category === 0 ? "INCOME" : "EXPENSE"}</td>
            <td class="tabular-nums">{Number(row.transaction.amount).toFixed(2)}</td>
            <td>{formatDate(row.start_date)}</td>
            <td>{every(row.frequency.type, row.frequency.value)}</td>
            <td>{ends(row.ending_condition)}</td>
            <td>{row.ended ? "YES" : "NO"}</td>
            <td>
              <form action="?/modify" method="POST" use:enhance>
                <input name="id" type="hidden" value={row.id} />
                <button class="btn btn-primary btn-sm" type="submit">View/Modify</button>
              </form>
            </td>
            <td>
              <form action="?/remove" method="POST" use:enhance>
                <input name="id" type="hidden" value={row.id} />
                <button
                  aria-label="Delete {row.transaction.name}"
                  class="btn btn-ghost btn-sm"
                  type="submit"
                >
                  ×
                </button>
              </form>
            </td>
          </tr>
        {:else}
          <tr><td colspan="9">No scheduled transactions.</td></tr>
        {/each}
      </tbody>
    </table>
  </div>

  <Paginator bind:page bind:size total={repetitions.length} />

  <Alerts {data} {form} />
</div>
