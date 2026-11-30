<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { onMount, untrack } from "svelte";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import {
    ArrowDownUp,
    CalendarRange,
    Check,
    ChevronDown,
    ChevronLeft,
    ChevronRight,
    Download,
    FileText,
    FileUp,
    Landmark,
    ListChecks,
    Receipt,
    Search
  } from "@lucide/svelte";
  import type { Category } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import FilterChip from "#lib/components/FilterChip.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import Menu from "#lib/ui/Menu.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { groupCategories } from "#lib/utils/categories.ts";
  import { openTransactionDialog, TRANSACTION_SAVED } from "#lib/utils/dialog.ts";
  import { filterEntries, filterQuery, PAGE_STEP, type Filter } from "#lib/utils/filters.ts";
  import { formatDay, formatMoney, formatSigned } from "#lib/utils/format.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import { groupByDay } from "#lib/utils/ledger.ts";
  import { ALL_TIME, monthLabel, shiftMonth } from "#lib/utils/period.ts";
  import { savedNotice } from "#lib/utils/notice.svelte.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice(TRANSACTION_SAVED);
  const messages = $derived(
    data.filterError ? { errorMsg: data.filterError } : (form ?? notice.current)
  );

  const returnTo = $derived(page.url.pathname + page.url.search);
  const notNowHref = $derived.by(() => {
    const url = new URL(page.url.href);
    url.searchParams.delete("similar");
    return url.pathname + url.search;
  });
  const similarForm = createForm();
  const bulkForm = createForm();
  let selectedCount = $state(0);
  let bulkList: HTMLElement | undefined = $state();
  const countSelected = () => {
    selectedCount = bulkList?.querySelectorAll("input[name=ids]:checked").length ?? 0;
  };
  const selectAll = (checked: boolean) => {
    bulkList?.querySelectorAll<HTMLInputElement>("input[name=ids]").forEach((box) => {
      box.checked = checked;
    });
    countSelected();
  };
  let hydrated = $state(false);
  onMount(() => (hydrated = true));
  $effect(() => {
    void data.transactions;
    untrack(() => selectAll(false));
  });

  const openDialog = openTransactionDialog;

  const currency = $derived(page.data.currentAccount?.currency ?? "USD");
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  const days = $derived(groupByDay(data.transactions));
  const net = $derived(data.income - data.spending);
  const thisMonth = $derived(data.today.slice(0, 7));

  const href = (filter: Filter, extra: Record<string, string> = {}) => {
    const query = filterQuery(filter);
    for (const [key, value] of Object.entries(extra)) query.set(key, value);
    return resolve("/transactions") + (query.size ? `?${query}` : "");
  };
  const atMonth = (month: string) =>
    href({ ...data.filter, month: month === thisMonth ? "" : month, start: "", end: "" });

  const periodName = $derived(
    data.period.kind === "month"
      ? monthLabel(data.period.month)
      : data.period.kind === "all"
        ? "All time"
        : "Custom range"
  );

  const presets = $derived.by(() => {
    const lastMonth = shiftMonth(thisMonth, -1);
    const isMonth = (month: string) => data.period.kind === "month" && data.period.month === month;
    return [
      { label: "This month", href: atMonth(thisMonth), current: isMonth(thisMonth) },
      { label: "Last month", href: atMonth(lastMonth), current: isMonth(lastMonth) },
      {
        label: "All time",
        href: href({ ...data.filter, month: ALL_TIME, start: "", end: "" }),
        current: data.period.kind === "all"
      }
    ];
  });

  const categoryValue = $derived.by(() => {
    const names = data.filter.category_id.map((id) =>
      id === "none" ? "Uncategorized" : (categoryById.get(Number(id))?.name ?? "Unknown")
    );
    return names.length > 1 ? `${names.length} selected` : names[0];
  });
  const amountValue = $derived.by(() => {
    const { min, max } = data.filter;
    const show = (value: string) => formatMoney(Number(value), currency);
    if (min && max) return `${show(min)} to ${show(max)}`;
    if (min) return `from ${show(min)}`;
    if (max) return `up to ${show(max)}`;
    return undefined;
  });

  const secondLine = (category: Category | undefined, memo: string, tags: string[]) =>
    [category?.name, memo, ...tags.map((tag) => `#${tag}`)].filter(Boolean).join(" · ");
  const showMonths = $derived(data.period.kind !== "month");

  let exportEncrypted = $state(false);
</script>

<svelte:head>
  <title>Transactions · Fintracker</title>
</svelte:head>

<!-- eslint-disable svelte/no-navigation-without-resolve -- href() and atMonth() resolve, then add a query -->

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Transactions">
    {#snippet actions()}
      {#if data.selecting}
        <Button href={href(data.filter)}>Done</Button>
      {:else}
        <Button href={href(data.filter, { select: "1" })}>
          <ListChecks aria-hidden="true" size={16} /> Select
        </Button>
      {/if}
      <Menu label="Import and export" class="btn-secondary border border-line">
        {#snippet trigger()}
          <ArrowDownUp aria-hidden="true" size={16} />
          <span class="hidden sm:inline">Import, export</span>
        {/snippet}
        <p class="menu-label">Import</p>
        <a class="menu-item" href={resolve("/import")}>
          <Landmark aria-hidden="true" size={16} /> Bank statement
        </a>
        <a class="menu-item" href="{resolve('/import')}#fintracker-heading">
          <FileUp aria-hidden="true" size={16} /> Fintracker export file
        </a>
        <hr />
        <p class="menu-label">Export the transactions shown</p>
        <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved, plus a query -->
        <a class="menu-item" href={resolve("/transactions/pdf") + `?${filterQuery(data.filter)}`}>
          <FileText aria-hidden="true" size={16} /> PDF report
        </a>
        <form action={resolve("/transactions/csv")} class="flex flex-col gap-2 p-1" method="post">
          {#each filterEntries(data.filter) as [name, value], index (index)}
            <input {name} type="hidden" {value} />
          {/each}
          <Toggle bind:checked={exportEncrypted} label="Encrypt export" name="encrypted" />
          {#if exportEncrypted}
            <label>
              <span class="sr-only">Export password</span>
              <input
                autocomplete="new-password"
                class="input w-full"
                name="password"
                placeholder="Password"
                required
                type="password"
              />
            </label>
          {/if}
          <button class="menu-item"><Download aria-hidden="true" size={16} /> CSV file</button>
        </form>
      </Menu>
      <Button href={resolve("/transactions/add")} onclick={openDialog} variant="primary">
        Add
      </Button>
    {/snippet}
  </PageHeader>
  <Alerts form={messages} />

  {#if data.similar && !data.selecting}
    <form
      action="?/similar"
      class="card flex flex-wrap items-center gap-3 p-3"
      method="post"
      use:enhance={similarForm.enhance}
    >
      <input name="id" type="hidden" value={data.similar.id} />
      <input name="return_to" type="hidden" value={returnTo} />
      <p class="min-w-0 flex-1">
        Set <strong>{data.similar.category}</strong> on {data.similar.count === 1
          ? "the other uncategorized transaction"
          : `the ${data.similar.count} other uncategorized transactions`} from
        <strong>{data.similar.payee}</strong>?
      </p>
      <Button aria-busy={similarForm.pending} disabled={similarForm.pending} variant="primary">
        Apply
      </Button>
      <Button href={notNowHref}>Not now</Button>
    </form>
  {/if}

  <div class="flex flex-wrap items-center gap-x-2 gap-y-2">
    {#if data.period.kind === "month"}
      <span class="flex items-center gap-1">
        <a
          aria-label="Previous month"
          class="btn btn-ghost btn-icon btn-sm"
          href={atMonth(shiftMonth(data.period.month, -1))}
          title="Previous month"
        >
          <ChevronLeft aria-hidden="true" size={18} />
        </a>
        <h2 class="min-w-32 text-center" aria-live="polite">{periodName}</h2>
        <a
          aria-label="Next month"
          class="btn btn-ghost btn-icon btn-sm"
          href={atMonth(shiftMonth(data.period.month, 1))}
          title="Next month"
        >
          <ChevronRight aria-hidden="true" size={18} />
        </a>
      </span>
    {:else}
      <h2 class="px-2">{periodName}</h2>
    {/if}
    <Menu align="start" class="chip h-8 gap-1.5 px-3 text-sm" label="Choose the period">
      {#snippet trigger()}
        <CalendarRange aria-hidden="true" size={14} /> Period
        <ChevronDown aria-hidden="true" size={14} />
      {/snippet}
      <nav aria-label="Period" class="flex flex-col">
        {#each presets as preset (preset.label)}
          <a
            aria-current={preset.current ? "page" : undefined}
            class="menu-item"
            href={preset.href}
          >
            <span class="flex-1">{preset.label}</span>
            {#if preset.current}<Check aria-hidden="true" size={16} />{/if}
          </a>
        {/each}
      </nav>
      <hr />
      <form action={resolve("/transactions")} class="flex flex-col gap-3 p-2" method="get">
        <p class="menu-label px-0">Custom range</p>
        {#each filterEntries( data.filter, ["month", "start", "end"] ) as [name, value], index (index)}
          <input {name} type="hidden" {value} />
        {/each}
        <label>
          <span class="field-label">Start date</span>
          <input
            class="input w-full"
            name="start"
            type="date"
            value={data.period.kind === "all" ? "" : data.period.start}
          />
        </label>
        <label>
          <span class="field-label">End date</span>
          <input
            class="input w-full"
            name="end"
            type="date"
            value={data.period.kind === "all" ? "" : data.period.end}
          />
        </label>
        <button class="btn btn-primary btn-sm self-start">Show range</button>
      </form>
    </Menu>
    <span class="flex-1"></span>
    <dl
      aria-label="Totals for the transactions shown"
      class="flex w-full flex-wrap gap-x-4 gap-y-1 text-sm sm:w-auto"
    >
      <div class="flex gap-1.5">
        <dt class="text-muted">Income</dt>
        <dd class="font-semibold">
          <Amount amount={data.income} class="amount-income" {currency} />
        </dd>
      </div>
      <div class="flex gap-1.5">
        <dt class="text-muted">Spending</dt>
        <dd class="font-semibold"><Amount amount={data.spending} {currency} /></dd>
      </div>
      <div class="flex gap-1.5">
        <dt class="text-muted">Net</dt>
        <dd class={["font-semibold tabular-nums", net > 0 && "text-income"]}>
          {formatSigned(net, currency)}
        </dd>
      </div>
    </dl>
  </div>

  <div class="flex flex-col gap-2 sm:flex-row sm:items-center">
    <form
      action={resolve("/transactions")}
      class="relative sm:min-w-56 sm:flex-1"
      method="get"
      role="search"
    >
      {#each filterEntries(data.filter, ["q"]) as [name, value], index (index)}
        <input {name} type="hidden" {value} />
      {/each}
      <Search aria-hidden="true" class="absolute top-2.5 left-3 text-muted" size={16} />
      <label class="sr-only" for="transaction-search">Search names and notes</label>
      <input
        class="input w-full py-1.5 pl-9"
        id="transaction-search"
        name="q"
        placeholder="Search names and notes"
        type="search"
        value={data.filter.q}
      />
    </form>
    <div
      class="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1 sm:mx-0 sm:overflow-visible sm:px-0 sm:pb-0"
    >
      {#key page.url.search}
        <FilterChip
          filter={data.filter}
          keys={["category_id"]}
          label="Category"
          value={categoryValue}
        >
          <fieldset class="flex max-h-72 flex-col gap-1 overflow-y-auto">
            <legend class="field-label">Categories</legend>
            <label class="flex items-center gap-2">
              <input
                checked={data.filter.category_id.includes("none")}
                class="rounded"
                name="category_id"
                type="checkbox"
                value="none"
              />
              Uncategorized
            </label>
            {#each groupCategories(data.categories) as group (group.name)}
              <p class="mt-1 text-xs text-muted">{group.name}</p>
              {#each group.categories as category (category.id)}
                <label class="flex items-center gap-2">
                  <input
                    checked={data.filter.category_id.includes(String(category.id))}
                    class="rounded"
                    name="category_id"
                    type="checkbox"
                    value={category.id}
                  />
                  {category.icon}
                  {category.name}
                </label>
              {/each}
            {/each}
          </fieldset>
        </FilterChip>
        <FilterChip
          filter={data.filter}
          keys={["type"]}
          label="Type"
          value={data.filter.type ? TYPE_LABELS[data.filter.type] : undefined}
        >
          <RadioGroup
            legend="Type"
            name="type"
            options={[
              { value: "", label: "Any" },
              { value: "income", label: TYPE_LABELS.income },
              { value: "expense", label: TYPE_LABELS.expense }
            ]}
            value={data.filter.type}
          />
        </FilterChip>
        <FilterChip
          filter={data.filter}
          keys={["tags"]}
          label="Tags"
          value={data.filter.tags.length ? data.filter.tags.join(", ") : undefined}
        >
          <TagInput
            label="Tags, all required"
            name="tags"
            onlySuggestions
            suggestions={data.tags.map((tag) => tag.name)}
            value={[...data.filter.tags]}
          />
        </FilterChip>
        <FilterChip filter={data.filter} keys={["min", "max"]} label="Amount" value={amountValue}>
          <label>
            <span class="field-label">Minimum amount</span>
            <input
              class="input w-40"
              min="0"
              name="min"
              step="0.01"
              type="number"
              value={data.filter.min}
            />
          </label>
          <label>
            <span class="field-label">Maximum amount</span>
            <input
              class="input w-40"
              min="0"
              name="max"
              step="0.01"
              type="number"
              value={data.filter.max}
            />
          </label>
        </FilterChip>
      {/key}
    </div>
  </div>

  <Card class="p-0">
    <div bind:this={bulkList} onchange={countSelected}>
      {#each days as day, index (day.date)}
        {#if showMonths && (index === 0 || days[index - 1].date.slice(0, 7) !== day.date.slice(0, 7))}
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
            <span>{formatDay(day.date, data.today)}</span>
            {#if day.transactions.length > 1}
              <span class="tabular-nums">{formatSigned(day.total, currency)}</span>
            {/if}
          </h3>
          <ul>
            {#each day.transactions as row (row.id)}
              {@const category =
                row.category_id === null ? undefined : categoryById.get(row.category_id)}
              <li class="border-b border-line last:border-b-0">
                {#if data.selecting}
                  <label
                    class="flex min-h-14 cursor-pointer items-center gap-3 px-4 py-2 hover:bg-subtle has-checked:bg-accent-soft"
                  >
                    <input
                      aria-label="Select {row.payee}, {formatMoney(row.amount, currency, row.type)}"
                      class="size-5 rounded"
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
                    href={resolve("/transactions/modify/[id=integer]", { id: String(row.id) })}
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
        <EmptyState
          description="Add one, import a file, or pick another period or filter."
          icon={Receipt}
          title="No transactions here"
        >
          {#snippet action()}
            <Button href={resolve("/transactions/add")} onclick={openDialog} variant="primary">
              Add a transaction
            </Button>
          {/snippet}
        </EmptyState>
      {/each}
    </div>
  </Card>

  {#if data.selecting && days.length}
    <form
      action="?/categorise"
      aria-label="Change the selected transactions"
      class="sticky bottom-20 z-10 card flex flex-wrap items-center gap-2 p-2 shadow-card lg:bottom-4"
      id="bulk"
      method="post"
      use:enhance={bulkForm.enhance}
    >
      <input name="return_to" type="hidden" value={returnTo} />
      {#if hydrated}
        <span aria-live="polite" class="px-2 text-sm font-medium tabular-nums">
          {selectedCount} selected
        </span>
        <Button
          onclick={() => selectAll(selectedCount < data.transactions.length)}
          size="sm"
          type="button"
        >
          {selectedCount < data.transactions.length ? "Select all" : "Clear"}
        </Button>
      {:else}
        <span class="px-2 text-sm font-medium">Tick rows, then</span>
      {/if}
      <span class="flex-1"></span>
      <label class="flex items-center gap-2">
        <span class="sr-only">Category for the selected transactions</span>
        <select class="input w-52" name="category_id" required>
          <option disabled selected value="">Set category...</option>
          <option value="none">Uncategorized</option>
          {#each groupCategories(data.categories) as group (group.name)}
            <optgroup label={group.name}>
              {#each group.categories as category (category.id)}
                <option value={String(category.id)}>{category.icon} {category.name}</option>
              {/each}
            </optgroup>
          {/each}
        </select>
      </label>
      <Button aria-busy={bulkForm.pending} disabled={bulkForm.pending} variant="primary">
        Apply
      </Button>
    </form>
  {/if}

  <p class="flex flex-wrap items-center justify-center gap-3 text-sm text-muted">
    Showing {data.transactions.length} of {data.total}
    {#if data.total > data.transactions.length && data.limit < 500}
      <a
        class="btn btn-secondary btn-sm"
        data-sveltekit-noscroll
        href={href(data.filter, { limit: String(data.limit + PAGE_STEP) })}
      >
        Load more
      </a>
    {/if}
  </p>
</div>

{#snippet rowBody(row: PageData["transactions"][number], category: Category | undefined)}
  {@const details = secondLine(category, row.memo, row.tags)}
  <CategoryIcon {category} />
  <span class="min-w-0 flex-1">
    <span class="block truncate font-medium">{row.payee}</span>
    {#if details}
      <span class="block truncate text-xs text-muted">{details}</span>
    {/if}
  </span>
  <Amount amount={row.amount} class="font-semibold" {currency} type={row.type} />
{/snippet}
