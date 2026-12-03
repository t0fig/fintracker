<script lang="ts">
  import { resolve } from "$app/paths";
  import { Receipt, Search } from "@lucide/svelte";
  import type { Category, Transaction } from "#lib/api.ts";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import { openTransactionDialog as openDialog } from "#lib/utils/dialog.ts";
  import type { Filter } from "#lib/utils/filters.ts";
  import { formatDay, formatMoney, formatSigned } from "#lib/utils/format.ts";
  import type { Day } from "#lib/utils/ledger.ts";
  import { monthLabel, type Period } from "#lib/utils/period.ts";
  import {
    clearedFilter,
    hasFilters,
    listQuery,
    noMatchesText,
    opensMonth,
    rowDetails
  } from "#lib/utils/transactionList.ts";

  let {
    list = $bindable(),
    account,
    days,
    categories,
    period,
    filter,
    keep,
    today,
    currency,
    selecting,
    returnTo
  }: {
    list?: HTMLElement;
    account: string;
    days: Day[];
    categories: Category[];
    period: Period;
    filter: Filter;
    keep: [string, string][];
    today: string;
    currency: string;
    selecting: boolean;
    returnTo: string;
  } = $props();

  const categoryById = $derived(new Map(categories.map((c) => [c.id, c])));
  const showMonths = $derived(period.kind !== "month");
  const clearQuery = $derived(listQuery(clearedFilter(filter), keep));
</script>

<!-- eslint-disable svelte/no-navigation-without-resolve -- resolved, then a query -->
<Card class="p-0">
  <div bind:this={list}>
    {#each days as day, index (day.date)}
      {#if showMonths && opensMonth(days, index)}
        <h2
          class="border-b border-line px-4 pt-3 pb-1.5 text-sm font-semibold first:rounded-t-card"
        >
          {monthLabel(day.date.slice(0, 7))}
        </h2>
      {/if}
      <section aria-labelledby="day-{day.date}">
        <h3
          class="flex justify-between border-b border-line bg-subtle px-4 py-1.5 text-xs font-medium text-muted first:rounded-t-card"
          id="day-{day.date}"
        >
          <span>{formatDay(day.date, today)}</span>
          {#if day.transactions.length > 1}
            <span class="tabular-nums">{formatSigned(day.total, currency)}</span>
          {/if}
        </h3>
        <ul>
          {#each day.transactions as row (row.id)}
            {@const category =
              row.category_id === null ? undefined : categoryById.get(row.category_id)}
            <li class="border-b border-line last:border-b-0" id="t{row.id}">
              {#if selecting}
                <label
                  class="flex min-h-14 cursor-pointer items-center gap-3 px-4 py-2 hover:bg-subtle has-checked:bg-accent-soft"
                >
                  <input
                    aria-label="Select {row.payee}, {formatMoney(row.amount, currency, row.type)}"
                    class="size-5 rounded"
                    data-type={row.type}
                    form="bulk"
                    name="ids"
                    type="checkbox"
                    value={row.id}
                  />
                  {@render rowBody(row, category)}
                </label>
              {:else}
                <a
                  aria-label="{row.payee}, {formatMoney(
                    row.amount,
                    currency,
                    row.type
                  )}, {category?.name ?? 'uncategorized'}, edit"
                  class="flex min-h-14 items-center gap-3 px-4 py-2 hover:bg-subtle focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-accent"
                  href="{resolve('/a/[account=integer]/transactions/modify/[id=integer]', {
                    account,
                    id: String(row.id)
                  })}?from={encodeURIComponent(returnTo)}"
                  onclick={openDialog}
                >
                  {@render rowBody(row, category)}
                </a>
              {/if}
            </li>
          {/each}
        </ul>
      </section>
    {:else}
      {#if hasFilters(filter)}
        <EmptyState description={noMatchesText(period)} icon={Search} title="No matches">
          {#snippet action()}
            <Button
              href={resolve("/a/[account=integer]/transactions", { account }) +
                (clearQuery ? `?${clearQuery}` : "")}
            >
              Clear search and filters
            </Button>
          {/snippet}
        </EmptyState>
      {:else}
        <EmptyState
          description="Add one, import a bank statement, or pick another period."
          icon={Receipt}
          title="No transactions here"
        >
          {#snippet action()}
            <Button
              href={resolve("/a/[account=integer]/transactions/add", { account })}
              onclick={openDialog}
              variant="primary"
            >
              Add transaction
            </Button>
          {/snippet}
        </EmptyState>
      {/if}
    {/each}
  </div>
</Card>

{#snippet rowBody(row: Transaction, category: Category | undefined)}
  {@const details = rowDetails(category, row.memo, row.tags)}
  <CategoryIcon {category} />
  <span class="min-w-0 flex-1">
    <span class="block truncate font-medium">{row.payee}</span>
    {#if details}
      <span class="block truncate text-xs text-muted">{details}</span>
    {/if}
  </span>
  <Amount amount={row.amount} class="font-semibold" {currency} type={row.type} />
{/snippet}
