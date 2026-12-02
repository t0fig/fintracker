<script lang="ts">
  import type { PageData } from "./$types";
  import { resolve } from "$app/paths";
  import { Repeat } from "@lucide/svelte";
  import type { Repetition } from "#lib/api.ts";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { formatDay } from "#lib/utils/format.ts";
  import { endsPhrase, repeatsLabel } from "#lib/utils/labels.ts";
  import { byNextDate, monthlyTotals } from "#lib/utils/recurring.ts";
  import { openDialog } from "#lib/utils/dialog.ts";

  let { data }: { data: PageData } = $props();

  const currency = $derived(data.activeAccount.currency);
  const account = $derived(String(data.activeAccount.id));
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  const sections = $derived(byNextDate(data.repetitions));
  const perMonth = $derived(monthlyTotals(data.repetitions, data.categories));

  const schedule = (row: Repetition) =>
    [
      row.next_date ? `Next ${formatDay(row.next_date, data.today)}` : "No more occurrences",
      repeatsLabel(row.frequency).toLowerCase(),
      endsPhrase(row.ending_condition)
    ]
      .filter(Boolean)
      .join(" · ");
</script>

<svelte:head>
  <title>Recurring · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="Each one is added to your transactions on its dates, today's included."
    title="Recurring"
  >
    {#snippet actions()}
      <Button
        class="hidden lg:inline-flex"
        href={resolve("/a/[account=integer]/recurring/add", { account })}
        onclick={openDialog}
        variant="primary"
      >
        Add recurring
      </Button>
    {/snippet}
  </PageHeader>

  {#if perMonth.income || perMonth.spending}
    <dl aria-label="Each month, about" class="grid grid-cols-2 gap-3">
      <div class="card p-3">
        <dt class="text-xs font-medium text-muted">Spending each month, about</dt>
        <dd class="mt-1 text-xl font-bold"><Amount amount={perMonth.spending} {currency} /></dd>
      </div>
      <div class="card p-3">
        <dt class="text-xs font-medium text-muted">Income each month, about</dt>
        <dd class="mt-1 text-xl font-bold">
          <Amount amount={perMonth.income} class="amount-income" {currency} />
        </dd>
      </div>
    </dl>
  {/if}

  {#each sections as section (section.name)}
    <Card aria-labelledby="section-{section.name}" class="p-0">
      <h2
        class="border-b border-line bg-subtle px-4 py-1.5 text-xs font-medium text-muted first:rounded-t-card"
        id="section-{section.name}"
      >
        {section.name}
      </h2>
      <ul>
        {#each section.repetitions as row (row.id)}
          {@const category =
            row.transaction.category_id === null
              ? undefined
              : categoryById.get(row.transaction.category_id)}
          <li class="border-b border-line last:border-b-0">
            <a
              aria-label="{row.transaction.payee}, {schedule(row)}, edit"
              class={[
                "flex min-h-14 items-center gap-3 px-4 py-2 hover:bg-subtle focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-accent",
                !row.next_date && "opacity-70"
              ]}
              href={resolve("/a/[account=integer]/recurring/modify/[id=integer]", {
                account,
                id: String(row.id)
              })}
              onclick={openDialog}
            >
              <CategoryIcon {category} />
              <span class="min-w-0 flex-1">
                <span class="block truncate font-medium">{row.transaction.payee}</span>
                <span class="block truncate text-xs text-muted">
                  {[schedule(row), category?.name].filter(Boolean).join(" · ")}
                </span>
              </span>
              <Amount
                amount={row.transaction.amount}
                class="font-semibold"
                {currency}
                type={row.transaction.type}
              />
            </a>
          </li>
        {/each}
      </ul>
    </Card>
  {:else}
    <Card>
      <EmptyState
        description="Rent, salary or subscriptions: add them once and they appear on their dates."
        icon={Repeat}
        title="Nothing recurring yet"
      >
        {#snippet action()}
          <Button
            href={resolve("/a/[account=integer]/recurring/add", { account })}
            onclick={openDialog}
            variant="primary"
          >
            Add recurring
          </Button>
        {/snippet}
      </EmptyState>
    </Card>
  {/each}
</div>
