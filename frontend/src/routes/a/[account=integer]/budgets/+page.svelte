<script lang="ts">
  import { ChevronLeft, ChevronRight } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import type { PageData } from "./$types";
  import Amount from "#lib/ui/Amount.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import {
    BUDGET_BAR,
    BUDGET_STATES,
    BUDGET_TEXT,
    budgetFill,
    budgetLabel,
    budgetLines,
    budgetState,
    budgetTotal,
    withoutLimit,
    type BudgetState
  } from "#lib/utils/budgets.ts";
  import { formatMoney } from "#lib/utils/format.ts";
  import { monthLabel, shiftMonth } from "#lib/utils/period.ts";

  let { data }: { data: PageData } = $props();

  const account = $derived(String(data.activeAccount.id));
  const currency = $derived(data.activeAccount.currency);
  const money = (value: number) => formatMoney(value, currency);
  const lines = $derived(budgetLines(data.categories, data.spending));
  const total = $derived(budgetTotal(lines));
  const open = $derived(withoutLimit(data.categories));
  const monthQuery = (month: string) => (month === data.thisMonth ? "" : `month=${month}`);
  const atMonth = (month: string) =>
    month === data.thisMonth
      ? resolve("/a/[account=integer]/budgets", { account })
      : resolve(`/a/[account=integer]/budgets?month=${month}`, { account });
  const spentIn = (id: number) =>
    resolve(
      `/a/[account=integer]/transactions?${new URLSearchParams([
        ...(monthQuery(data.month) ? [["month", data.month]] : []),
        ["category_id", String(id)]
      ])}`,
      { account }
    );
</script>

<svelte:head>
  <title>Budgets · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="Each spending category's monthly limit against what it spent."
    title="Budgets"
  />

  <div class="flex items-center gap-1">
    <a
      aria-label="Previous month"
      class="btn btn-ghost btn-icon btn-sm"
      href={atMonth(shiftMonth(data.month, -1))}
      title="Previous month"
    >
      <ChevronLeft aria-hidden="true" size={18} />
    </a>
    <h2 aria-live="polite" class="min-w-40 text-center">{monthLabel(data.month)}</h2>
    <a
      aria-label="Next month"
      class="btn btn-ghost btn-icon btn-sm"
      href={atMonth(shiftMonth(data.month, 1))}
      title="Next month"
    >
      <ChevronRight aria-hidden="true" size={18} />
    </a>
  </div>

  {#if lines.length === 0}
    <Card>
      <h2>No budgets yet</h2>
      <p class="mt-1 text-muted">
        Give a spending category a monthly limit and it shows here, with what is left.
      </p>
    </Card>
  {:else}
    {@const state = budgetState(total.spent, total.limit)}
    <Card aria-labelledby="total-heading" class="p-5">
      <h2 class="text-xs font-medium text-muted" id="total-heading">All budgets</h2>
      <p class="mt-1.5">
        <Amount amount={total.spent} class="hero-figure text-3xl" {currency} />
        <span class="text-muted">spent of {money(total.limit)}</span>
      </p>
      {@render meter(total.spent, total.limit, state)}
    </Card>

    <Card aria-labelledby="limits-heading" class="p-0">
      <h2 class="px-4 pt-4 pb-2" id="limits-heading">By category</h2>
      <ul>
        {#each lines as line (line.category.id)}
          <li class="border-t border-line">
            <a
              aria-label="{line.category.name}, {money(line.spent)} of {money(
                line.limit
              )}, {BUDGET_STATES[line.state]}, {budgetLabel(
                line.spent,
                line.limit,
                money
              )}, show transactions"
              class="block px-4 py-3 hover:bg-subtle"
              href={spentIn(line.category.id)}
            >
              <span class="flex items-center gap-3">
                <CategoryIcon category={line.category} size="sm" />
                <span class="min-w-0 flex-1 truncate font-medium">{line.category.name}</span>
                <span class="text-sm whitespace-nowrap">
                  <Amount amount={line.spent} {currency} />
                  <span class="text-muted">of {money(line.limit)}</span>
                </span>
              </span>
              {@render meter(line.spent, line.limit, line.state)}
            </a>
          </li>
        {/each}
      </ul>
    </Card>
  {/if}

  {#if open.length > 0}
    <Card aria-labelledby="open-heading" class="p-0">
      <h2 class="px-4 pt-4" id="open-heading">Without a limit</h2>
      <p class="px-4 pb-2 text-sm text-muted">Set one on the category.</p>
      <ul>
        {#each open as category (category.id)}
          <li class="border-t border-line">
            <a
              class="flex items-center gap-3 px-4 py-2 hover:bg-subtle"
              href={resolve("/a/[account=integer]/settings/categories/[id=integer]", {
                account,
                id: String(category.id)
              })}
            >
              <CategoryIcon {category} size="sm" />
              <span class="min-w-0 flex-1 truncate font-medium">{category.name}</span>
              <span class="text-sm font-medium text-accent-fg">Set a limit</span>
            </a>
          </li>
        {/each}
      </ul>
    </Card>
  {/if}
</div>

{#snippet meter(spent: number, limit: number, state: BudgetState)}
  <span class="mt-2.5 flex items-center gap-3">
    <span aria-hidden="true" class="meter flex-1">
      <span
        class={["meter-fill", BUDGET_BAR[state]]}
        style:width="{Math.max(2, budgetFill(spent, limit) * 100)}%"
      ></span>
    </span>
    <span class="w-44 shrink-0 text-right text-xs whitespace-nowrap text-muted">
      {#if state !== "under"}
        <span class={["font-medium", BUDGET_TEXT[state]]}>{BUDGET_STATES[state]}</span> ·
      {/if}
      {budgetLabel(spent, limit, money)}
    </span>
  </span>
{/snippet}
