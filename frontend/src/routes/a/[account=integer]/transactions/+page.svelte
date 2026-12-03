<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { ListChecks } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import BulkBar from "#lib/components/BulkBar.svelte";
  import DayList from "#lib/components/DayList.svelte";
  import PeriodBar from "#lib/components/PeriodBar.svelte";
  import TransactionFilters from "#lib/components/TransactionFilters.svelte";
  import TransactionsMenu from "#lib/components/TransactionsMenu.svelte";
  import Button from "#lib/ui/Button.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { openTransactionDialog as openDialog } from "#lib/utils/dialog.ts";
  import { MAX_LIMIT, PAGE_STEP } from "#lib/utils/filters.ts";
  import { groupByDay } from "#lib/utils/ledger.ts";
  import { listQuery } from "#lib/utils/transactionList.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const messages = $derived(data.filterError ? { errorMsg: data.filterError } : form);
  const returnTo = $derived(page.url.pathname + page.url.search);
  const currency = $derived(data.activeAccount.currency);
  const account = $derived(String(data.activeAccount.id));
  const list = $derived(resolve("/a/[account=integer]/transactions", { account }));
  const days = $derived(groupByDay(data.transactions));
  const keep: [string, string][] = $derived(data.selecting ? [["select", "1"]] : []);
  const href = (query: string) => list + (query ? `?${query}` : "");
  const moreHref = $derived(
    href(listQuery(data.filter, [...keep, ["limit", String(data.limit + PAGE_STEP)]]))
  );
  let bulkList: HTMLElement | undefined = $state();
</script>

<svelte:head>
  <title>Transactions · Fintracker</title>
</svelte:head>

<!-- eslint-disable svelte/no-navigation-without-resolve -- href() resolves, then adds a query -->

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Transactions">
    {#snippet actions()}
      {#if data.selecting}
        <Button class="min-w-24" href={href(listQuery(data.filter))}>Done</Button>
      {:else if data.total === 0}
        <Button class="min-w-24" disabled type="button">
          <ListChecks aria-hidden="true" size={16} /> Select
        </Button>
      {:else}
        <Button class="min-w-24" href={href(listQuery(data.filter, [...keep, ["select", "1"]]))}>
          <ListChecks aria-hidden="true" size={16} /> Select
        </Button>
      {/if}
      <TransactionsMenu {account} filter={data.filter} />
      <Button
        class="hidden lg:inline-flex"
        href="{resolve('/a/[account=integer]/transactions/add', {
          account
        })}?from={encodeURIComponent(returnTo)}"
        onclick={openDialog}
        variant="primary"
      >
        Add transaction
      </Button>
    {/snippet}
  </PageHeader>
  <Alerts form={messages} />

  <PeriodBar
    {account}
    {currency}
    filter={data.filter}
    income={data.income}
    {keep}
    period={data.period}
    spending={data.spending}
    today={data.today}
  />

  <TransactionFilters
    {account}
    categories={data.categories}
    {currency}
    filter={data.filter}
    {keep}
    tags={data.tags}
  />

  <DayList
    bind:list={bulkList}
    {account}
    categories={data.categories}
    {currency}
    {days}
    filter={data.filter}
    {keep}
    period={data.period}
    {returnTo}
    selecting={data.selecting}
    today={data.today}
  />

  {#if data.selecting && days.length}
    <BulkBar
      categories={data.categories}
      list={bulkList}
      {returnTo}
      total={data.total}
      transactions={data.transactions}
    />
  {/if}

  {#if data.total > 0}
    <p class="flex flex-wrap items-center justify-center gap-3 text-sm text-muted">
      Showing {data.transactions.length} of {data.total}
      {#if data.total > data.transactions.length && data.limit < MAX_LIMIT}
        <a
          class="btn btn-secondary btn-sm"
          data-sveltekit-reset="false"
          href="{moreHref}#t{data.transactions[data.transactions.length - 1]?.id}"
        >
          Load more
        </a>
      {:else if data.total > data.transactions.length}
        <span>Narrow the period or filters to see the rest.</span>
      {/if}
    </p>
  {/if}
</div>
