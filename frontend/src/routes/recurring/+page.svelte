<script lang="ts">
  import type { PageData } from "./$types";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { Repeat } from "@lucide/svelte";
  import type { Repetition } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { formatDay } from "#lib/utils/format.ts";
  import { endsLabel, repeatsLabel } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.svelte.ts";
  import { byNextDate, monthlyTotals } from "#lib/utils/recurring.ts";
  import { openDialog } from "#lib/utils/dialog.ts";

  let { data }: { data: PageData } = $props();

  const notice = savedNotice({
    added: "Recurring transaction added.",
    modified: "Recurring transaction saved.",
    deleted: "Recurring transaction deleted."
  });

  const currency = $derived(page.data.currentAccount?.currency ?? "USD");
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  const sections = $derived(byNextDate(data.repetitions));
  const perMonth = $derived(monthlyTotals(data.repetitions, data.categories));

  const schedule = (row: Repetition) =>
    [
      repeatsLabel(row.frequency),
      row.next_date ? `next ${formatDay(row.next_date, data.today)}` : "no more occurrences",
      row.ending_condition.ending_type === "never" ? "" : `ends ${endsLabel(row.ending_condition)}`
    ]
      .filter(Boolean)
      .join(" · ");
</script>

<svelte:head>
  <title>Recurring · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="Each one adds its transaction on its dates, including today's."
    title="Recurring"
  >
    {#snippet actions()}
      <Button href={resolve("/recurring/add")} onclick={openDialog} variant="primary">Add</Button>
    {/snippet}
  </PageHeader>
  <Alerts form={notice.current} />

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
              href={resolve("/recurring/modify/[id=integer]", { id: String(row.id) })}
              onclick={openDialog}
            >
              <CategoryIcon {category} />
              <span class="min-w-0 flex-1">
                <span class="block truncate font-medium">{row.transaction.payee}</span>
                <span class="block truncate text-xs text-muted">
                  {[category?.name, schedule(row)].filter(Boolean).join(" · ")}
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
          <Button href={resolve("/recurring/add")} onclick={openDialog} variant="primary">
            Add a recurring transaction
          </Button>
        {/snippet}
      </EmptyState>
    </Card>
  {/each}
</div>
