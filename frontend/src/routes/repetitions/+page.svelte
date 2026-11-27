<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { page as appPage } from "$app/state";
  import { X } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import Paginator from "#lib/components/Paginator.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { formatDate } from "#lib/utils/dates.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { TYPE_LABELS, endsLabel, repeatsLabel } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.ts";
  import { pageSlice } from "#lib/utils/pagination.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice({
    added: "Scheduled transaction added.",
    modified: "Scheduled transaction saved."
  });
  const removing = createForm();
  const currency = $derived(appPage.data.currentAccount?.currency ?? "USD");

  let page = $state(0);
  let size = $state(5);
  const visible = $derived(pageSlice(data.repetitions, page, size));
</script>

<svelte:head>
  <title>Scheduled transactions · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-4">
  <PageHeader title="Scheduled transactions">
    {#snippet actions()}
      <Button href={resolve("/repetitions/add")} variant="primary">Add</Button>
    {/snippet}
  </PageHeader>
  <Alerts form={form ?? notice} />

  <!-- relative: keeps the sr-only header text inside the scroll container. -->
  <div class="card relative overflow-x-auto">
    <table class="data-table">
      <caption class="sr-only">Scheduled transactions</caption>
      <thead>
        <tr>
          <th scope="col">Payee</th>
          <th scope="col">Type</th>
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
            <td>{row.transaction.payee}</td>
            <td>{TYPE_LABELS[row.transaction.type]}</td>
            <td>
              <Amount amount={row.transaction.amount} {currency} type={row.transaction.type} />
            </td>
            <td>{formatDate(row.start_date)}</td>
            <td>{repeatsLabel(row.frequency)}</td>
            <td>{endsLabel(row.ending_condition)}</td>
            <td>{row.ended ? "Yes" : "No"}</td>
            <td>
              <div class="flex justify-center gap-2">
                <Button
                  aria-label="View or modify {row.transaction.payee}"
                  href={resolve("/repetitions/modify/[id=integer]", { id: String(row.id) })}
                  size="sm"
                >
                  View/Modify
                </Button>
                <form
                  action="?/remove"
                  data-confirm="Delete the scheduled transaction {row.transaction
                    .payee}? Transactions it already created stay."
                  method="POST"
                  use:enhance={removing.enhance}
                >
                  <input name="id" type="hidden" value={row.id} />
                  <IconButton
                    disabled={removing.pending}
                    icon={X}
                    label="Delete {row.transaction.payee}"
                    size="sm"
                  />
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
