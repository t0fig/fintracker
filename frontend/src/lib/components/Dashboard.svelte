<script lang="ts">
  import { ArrowDownToLine, Plus, Shapes, Tags } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import type { Category, CategoryTotal, MonthTotal, Repetition, Transaction } from "#lib/api.ts";
  import MonthChart from "#lib/components/MonthChart.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import {
    BUDGET_BAR,
    BUDGET_STATES,
    BUDGET_TEXT,
    budgetFill,
    budgetLabel,
    budgetState
  } from "#lib/utils/budgets.ts";
  import {
    categoryShares,
    compareToLastMonth,
    fromFirstActive,
    sharePercent
  } from "#lib/utils/dashboard.ts";
  import { openTransactionDialog } from "#lib/utils/dialog.ts";
  import { formatDay, formatMoney, formatSigned } from "#lib/utils/format.ts";
  import { monthLabel } from "#lib/utils/period.ts";

  let {
    data,
    account,
    currency
  }: {
    data: {
      today: string;
      month: string;
      previousMonth: string;
      balance: number;
      income: number;
      spending: number;
      lastIncome: number;
      lastSpending: number;
      byCategory: CategoryTotal[];
      months: MonthTotal[];
      upcoming: Repetition[];
      recent: Transaction[];
      categories: Category[];
      uncategorised: number;
    };
    currency: string;
    account: string;
  } = $props();

  const money = (value: number) => formatMoney(value, currency);
  const lastName = $derived(monthLabel(data.previousMonth).split(" ")[0]);
  const shares = $derived(categoryShares(data.byCategory, data.categories));
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  const net = $derived(data.income - data.spending);
  const splitCents = (text: string) => {
    const dot = text.lastIndexOf(".");
    return dot === -1 ? [text, ""] : [text.slice(0, dot), text.slice(dot)];
  };
  const categoryOf = (id: number | null) => (id === null ? undefined : categoryById.get(id));
  const list = $derived(resolve("/a/[account=integer]/transactions", { account }));
  const addTransaction = $derived(resolve("/a/[account=integer]/transactions/add", { account }));
  const filterHref = (filter: string) =>
    resolve(`/a/[account=integer]/transactions?${new URLSearchParams({ category_id: filter })}`, {
      account
    });
</script>

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader description="Your month so far" title={monthLabel(data.month)}>
    {#snippet actions()}
      <Button
        class="hidden lg:inline-flex"
        href={addTransaction}
        onclick={openTransactionDialog}
        variant="primary"
      >
        Add transaction
      </Button>
    {/snippet}
  </PageHeader>

  {#if data.recent.length === 0}
    <Card>
      <h2>Get started</h2>
      <p class="mt-1 text-muted">Three steps to a month you can read at a glance.</p>
      <ol class="mt-4 grid gap-3 sm:grid-cols-3">
        {#each [{ href: addTransaction, icon: Plus, title: "Add a transaction", text: "Amount, name and a category." }, { href: resolve( "/a/[account=integer]/import", { account } ), icon: ArrowDownToLine, title: "Import a statement", text: "A CSV from your bank; you check every row first." }, { href: resolve( "/a/[account=integer]/settings#categories", { account } ), icon: Shapes, title: "Review categories", text: "Rename, recolor or add your own." }] as step, index (step.href)}
          <li>
            <a
              class="flex h-full gap-3 rounded-card border border-line p-3 hover:bg-subtle"
              href={step.href}
              onclick={openTransactionDialog}
            >
              <span
                class="grid size-9 shrink-0 place-items-center rounded-full bg-accent-soft text-accent-fg"
              >
                <step.icon aria-hidden="true" size={18} />
              </span>
              <span>
                <span class="block font-semibold">{index + 1}. {step.title}</span>
                <span class="block text-xs text-muted">{step.text}</span>
              </span>
            </a>
          </li>
        {/each}
      </ol>
    </Card>
  {:else}
    {#if data.uncategorised > 0}
      <a
        class="card flex items-center gap-3 p-3 hover:bg-subtle"
        href={resolve("/a/[account=integer]/transactions?month=all&category_id=none&select=1", {
          account
        })}
      >
        <span
          class="grid size-9 shrink-0 place-items-center rounded-full bg-accent-soft text-accent-fg"
        >
          <Tags aria-hidden="true" size={18} />
        </span>
        <span class="min-w-0 flex-1">
          <span class="block font-semibold">
            {data.uncategorised === 1
              ? "1 transaction needs a category"
              : `${data.uncategorised} transactions need a category`}
          </span>
          <span class="block text-xs text-muted">Pick several at once and set it in one go.</span>
        </span>
        <span class="text-sm font-medium text-accent-fg">Review</span>
      </a>
    {/if}
    {@const [netWhole, netCents] = splitCents(formatSigned(net, currency))}
    <section aria-label="This month" class="card p-5">
      <dl class="grid gap-5 md:grid-cols-[1.3fr_1fr_1fr]">
        <div>
          <dt class="text-xs font-medium text-muted">Net this month</dt>
          <dd class={["hero-figure mt-1.5", net > 0 && "text-income"]}>
            {netWhole}<span class="text-2xl opacity-70">{netCents}</span>
          </dd>
          <dd class="mt-2 text-xs text-muted">
            All time <Amount amount={data.balance} class="font-medium text-fg" {currency} />
          </dd>
        </div>
        <div class="@container border-line md:border-l md:pl-5">
          <dt class="text-xs font-medium text-muted">Spending</dt>
          <dd class="stat-figure font-semibold">
            <Amount amount={data.spending} {currency} />
          </dd>
          <dd class="mt-1 text-xs text-muted">
            {compareToLastMonth(data.spending, data.lastSpending, lastName, money)}
          </dd>
        </div>
        <div class="@container border-line md:border-l md:pl-5">
          <dt class="text-xs font-medium text-muted">Income</dt>
          <dd class="stat-figure font-semibold">
            <Amount amount={data.income} class="amount-income" {currency} />
          </dd>
          <dd class="mt-1 text-xs text-muted">
            {compareToLastMonth(data.income, data.lastIncome, lastName, money)}
          </dd>
        </div>
      </dl>
    </section>

    <Card aria-labelledby="months-heading" class="p-5">
      <h2 id="months-heading">By month</h2>
      <div class="mt-3"><MonthChart {currency} months={fromFirstActive(data.months)} /></div>
    </Card>

    <div class="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
      <Card aria-labelledby="where-heading">
        <h2 id="where-heading">Where it went</h2>
        {#if shares.length === 0}
          <p class="mt-2 text-muted">No spending this month yet.</p>
        {:else}
          <ul class="mt-3 flex flex-col gap-3">
            {#each shares as line (line.key)}
              {@const limit =
                line.category?.kind === "expense" ? line.category.monthly_limit : null}
              {@const budget =
                limit === null
                  ? ""
                  : `, ${BUDGET_STATES[budgetState(line.amount, limit)]}, ${budgetLabel(line.amount, limit, money)} of ${money(limit)}`}
              {@const body = `${line.name}, ${money(line.amount)}, ${sharePercent(line.share)}${budget}`}
              <li>
                {#if line.filter}
                  <a
                    aria-label="{body}, show transactions"
                    class="share-row hover:bg-subtle"
                    href={filterHref(line.filter)}
                  >
                    {@render share(line)}
                  </a>
                {:else}
                  <span class="share-row">{@render share(line)}</span>
                {/if}
              </li>
            {/each}
          </ul>
        {/if}
      </Card>

      <div class="flex flex-col gap-4">
        <Card aria-labelledby="upcoming-heading" class="p-0">
          <h2 class="px-4 pt-4 pb-2" id="upcoming-heading">Coming up</h2>
          {#if data.upcoming.length === 0}
            <p class="px-4 pb-4 text-muted">
              Nothing scheduled.
              <a
                class="text-accent-fg underline"
                href={resolve("/a/[account=integer]/recurring/add", { account })}
                onclick={openTransactionDialog}
              >
                Add a recurring transaction
              </a>
            </p>
          {:else}
            <ul>
              {#each data.upcoming as row (row.id)}
                <li class="border-t border-line">
                  <a
                    aria-label="{row.transaction.payee}, {row.next_date
                      ? formatDay(row.next_date, data.today)
                      : ''}, edit"
                    class="flex items-center gap-3 px-4 py-2 hover:bg-subtle"
                    href={resolve("/a/[account=integer]/recurring/modify/[id=integer]", {
                      account,
                      id: String(row.id)
                    })}
                    onclick={openTransactionDialog}
                  >
                    <CategoryIcon category={categoryOf(row.transaction.category_id)} size="sm" />
                    <span class="min-w-0 flex-1">
                      <span class="block truncate font-medium">{row.transaction.payee}</span>
                      <span class="block text-xs text-muted">
                        {row.next_date ? formatDay(row.next_date, data.today) : ""}
                      </span>
                    </span>
                    <Amount
                      amount={row.transaction.amount}
                      {currency}
                      type={row.transaction.type}
                    />
                  </a>
                </li>
              {/each}
            </ul>
          {/if}
        </Card>

        <Card aria-labelledby="recent-heading" class="p-0">
          <div class="flex items-center justify-between px-4 pt-4 pb-2">
            <h2 id="recent-heading">Recent</h2>
            <a class="text-sm text-accent-fg underline" href={list}>All transactions</a>
          </div>
          <ul>
            {#each data.recent as row (row.id)}
              <li class="border-t border-line">
                <a
                  aria-label="{row.payee}, {formatMoney(row.amount, currency, row.type)}, edit"
                  class="flex items-center gap-3 px-4 py-2 hover:bg-subtle"
                  href={resolve("/a/[account=integer]/transactions/modify/[id=integer]", {
                    account,
                    id: String(row.id)
                  })}
                  onclick={openTransactionDialog}
                >
                  <CategoryIcon category={categoryOf(row.category_id)} size="sm" />
                  <span class="min-w-0 flex-1">
                    <span class="block truncate font-medium">{row.payee}</span>
                    <span class="block text-xs text-muted">{formatDay(row.date, data.today)}</span>
                  </span>
                  <Amount amount={row.amount} {currency} type={row.type} />
                </a>
              </li>
            {/each}
          </ul>
        </Card>
      </div>
    </div>
  {/if}
</div>

{#snippet share(line: ReturnType<typeof categoryShares>[number])}
  {@const limit = line.category?.kind === "expense" ? line.category.monthly_limit : null}
  {@const state = limit === null ? undefined : budgetState(line.amount, limit)}
  <span class="flex items-center gap-3">
    <CategoryIcon category={line.category ?? null} size="sm" />
    <span class="flex-1 truncate font-medium">{line.name}</span>
    <span class="text-xs text-muted tabular-nums">{sharePercent(line.share)}</span>
    <Amount amount={line.amount} class="w-24 text-right" {currency} />
  </span>
  <span aria-hidden="true" class="meter mt-2">
    <span
      class={["meter-fill", state ? BUDGET_BAR[state] : "bg-chart"]}
      style:width="{Math.max(
        2,
        (limit === null ? line.share : budgetFill(line.amount, limit)) * 100
      )}%"
    ></span>
  </span>
  {#if limit !== null && state}
    <span class="mt-1 block text-xs text-muted">
      {#if state !== "under"}
        <span class={["font-medium", BUDGET_TEXT[state]]}>{BUDGET_STATES[state]}</span> ·
      {/if}
      {budgetLabel(line.amount, limit, money)} of {money(limit)}
    </span>
  {/if}
{/snippet}
