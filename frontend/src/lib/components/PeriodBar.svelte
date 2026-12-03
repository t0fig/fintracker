<script lang="ts">
  import { resolve } from "$app/paths";
  import { ChevronLeft, ChevronRight } from "@lucide/svelte";
  import PeriodMenu from "#lib/components/PeriodMenu.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import type { Filter } from "#lib/utils/filters.ts";
  import { formatSigned } from "#lib/utils/format.ts";
  import { shiftMonth, type Period } from "#lib/utils/period.ts";
  import { listQuery, monthFilter, periodName } from "#lib/utils/transactionList.ts";

  let {
    account,
    period,
    filter,
    today,
    keep,
    income,
    spending,
    currency
  }: {
    account: string;
    period: Period;
    filter: Filter;
    today: string;
    keep: [string, string][];
    income: number;
    spending: number;
    currency: string;
  } = $props();

  const thisMonth = $derived(today.slice(0, 7));
  const net = $derived(income - spending);
  const atMonth = (month: string) => {
    const query = listQuery(monthFilter(filter, month, thisMonth), keep);
    return resolve("/a/[account=integer]/transactions", { account }) + (query ? `?${query}` : "");
  };
</script>

<!-- eslint-disable svelte/no-navigation-without-resolve -- atMonth() resolves, then adds a query -->
<div class="flex flex-wrap items-center gap-x-2 gap-y-2">
  <span class="flex items-center gap-1">
    {#if period.kind === "month"}
      <a
        aria-label="Previous month"
        class="btn btn-ghost btn-icon btn-sm"
        href={atMonth(shiftMonth(period.month, -1))}
        title="Previous month"
      >
        <ChevronLeft aria-hidden="true" size={18} />
      </a>
    {:else}
      <span aria-hidden="true" class="btn btn-icon btn-sm invisible"></span>
    {/if}
    <h2 class="min-w-32 text-center" aria-live="polite">{periodName(period)}</h2>
    {#if period.kind === "month"}
      <a
        aria-label="Next month"
        class="btn btn-ghost btn-icon btn-sm"
        href={atMonth(shiftMonth(period.month, 1))}
        title="Next month"
      >
        <ChevronRight aria-hidden="true" size={18} />
      </a>
    {:else}
      <span aria-hidden="true" class="btn btn-icon btn-sm invisible"></span>
    {/if}
  </span>
  <PeriodMenu {account} {filter} {keep} {period} {thisMonth} />
  <span class="flex-1"></span>
  <dl
    aria-label="Totals for the transactions shown"
    class="flex w-full flex-wrap gap-x-4 gap-y-1 text-sm sm:w-auto"
  >
    <div class="flex gap-1.5">
      <dt class="text-muted">Income</dt>
      <dd class="font-semibold">
        <Amount amount={income} class="amount-income" {currency} />
      </dd>
    </div>
    <div class="flex gap-1.5">
      <dt class="text-muted">Spending</dt>
      <dd class="font-semibold"><Amount amount={spending} {currency} /></dd>
    </div>
    <div class="flex gap-1.5">
      <dt class="text-muted">Net</dt>
      <dd class={["font-semibold tabular-nums", net > 0 && "text-income"]}>
        {formatSigned(net, currency)}
      </dd>
    </div>
  </dl>
</div>
