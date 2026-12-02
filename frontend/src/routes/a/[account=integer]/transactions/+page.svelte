<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { onMount, untrack } from "svelte";
  import { enhance, type SubmitFunction } from "$app/forms";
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
  import { openTransactionDialog } from "#lib/utils/dialog.ts";
  import {
    filterEntries,
    filterQuery,
    MAX_LIMIT,
    PAGE_STEP,
    type Filter
  } from "#lib/utils/filters.ts";
  import { formatDay, formatMoney, formatSigned } from "#lib/utils/format.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import { groupByDay } from "#lib/utils/ledger.ts";
  import { ALL_TIME, monthLabel, shiftMonth } from "#lib/utils/period.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { withoutParams } from "#lib/utils/flash.ts";
  import { toasts } from "#lib/utils/toasts.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const messages = $derived(data.filterError ? { errorMsg: data.filterError } : form);

  const returnTo = $derived(page.url.pathname + page.url.search);
  const actionQuery = $derived.by(() => {
    const query = withoutParams(page.url, ["saved", "on", "undo", "similar"]).slice(
      page.url.pathname.length
    );
    return query ? `${query}&` : "?";
  });
  const bulkForm = createForm();
  let selectedCount = $state(0);
  let selectedTypes: string[] = $state([]);
  let bulkList: HTMLElement | undefined = $state();
  const countSelected = () => {
    const ticked = [
      ...(bulkList?.querySelectorAll<HTMLInputElement>("input[name=ids]:checked") ?? [])
    ];
    selectedCount = ticked.length;
    selectedTypes = [...new Set(ticked.map((box) => box.dataset.type ?? ""))];
  };
  const bulkGroups = $derived(
    selectedTypes.length === 1 && (selectedTypes[0] === "income" || selectedTypes[0] === "expense")
      ? groupCategories(data.categories, selectedTypes[0])
      : selectedTypes.length > 1
        ? groupCategories(data.categories.filter((category) => category.kind === "transfer"))
        : groupCategories(data.categories)
  );
  const selectAll = (checked: boolean) => {
    bulkList?.querySelectorAll<HTMLInputElement>("input[name=ids]").forEach((box) => {
      box.checked = checked;
    });
    countSelected();
  };
  let bulkCategory: HTMLSelectElement | undefined = $state();
  const bulkSubmit: SubmitFunction = (input) => {
    const problem =
      input.formData.getAll("ids").length === 0
        ? "Tick at least one transaction."
        : input.formData.get("category_id")
          ? undefined
          : "Choose a category.";
    if (problem) {
      input.cancel();
      toasts.error(problem);
      bulkCategory?.focus();
      return;
    }
    return bulkForm.enhance(input);
  };
  let hydrated = $state(false);
  onMount(() => (hydrated = true));
  $effect(() => {
    void data.transactions;
    untrack(() => selectAll(false));
  });

  const openDialog = openTransactionDialog;

  const currency = $derived(data.activeAccount.currency);
  const account = $derived(String(data.activeAccount.id));
  const list = $derived(resolve("/a/[account=integer]/transactions", { account }));
  const categoryById = $derived(new Map(data.categories.map((c) => [c.id, c])));
  const days = $derived(groupByDay(data.transactions));
  const net = $derived(data.income - data.spending);
  const thisMonth = $derived(data.today.slice(0, 7));

  const keep: [string, string][] = $derived(data.selecting ? [["select", "1"]] : []);
  const href = (filter: Filter, extra: Record<string, string> = {}) => {
    const query = filterQuery(filter);
    for (const [key, value] of [...keep, ...Object.entries(extra)]) query.set(key, value);
    return list + (query.size ? `?${query}` : "");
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
  const moreHref = $derived(href(data.filter, { limit: String(data.limit + PAGE_STEP) }));
  const filtered = $derived(filterEntries(data.filter, ["month", "start", "end"]).length > 0);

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
        <Button
          class="min-w-24"
          href={list + (filterQuery(data.filter).size ? `?${filterQuery(data.filter)}` : "")}
        >
          Done
        </Button>
      {:else if data.total === 0}
        <Button class="min-w-24" disabled type="button">
          <ListChecks aria-hidden="true" size={16} /> Select
        </Button>
      {:else}
        <Button class="min-w-24" href={href(data.filter, { select: "1" })}>
          <ListChecks aria-hidden="true" size={16} /> Select
        </Button>
      {/if}
      <Menu label="Import, export" class="btn-secondary border border-line">
        {#snippet trigger()}
          <ArrowDownUp aria-hidden="true" size={16} />
          <span>Import, export</span>
        {/snippet}
        <p class="menu-label">Import</p>
        <a class="menu-item" href={resolve("/a/[account=integer]/import", { account })}>
          <Landmark aria-hidden="true" size={16} /> Bank statement
        </a>
        <a
          class="menu-item"
          href="{resolve('/a/[account=integer]/import', { account })}#fintracker-heading"
        >
          <FileUp aria-hidden="true" size={16} /> Restore a Fintracker export
        </a>
        <hr />
        <p class="menu-label">Export the transactions shown</p>
        <a
          class="menu-item"
          href={resolve("/a/[account=integer]/transactions/pdf", { account }) +
            `?${filterQuery(data.filter)}`}
        >
          <FileText aria-hidden="true" size={16} /> PDF report
        </a>
        <form
          action={resolve("/a/[account=integer]/transactions/csv", { account })}
          class="flex flex-col gap-2"
          method="post"
        >
          {#each filterEntries(data.filter) as [name, value], index (index)}
            <input {name} type="hidden" {value} />
          {/each}
          <div class="flex flex-col gap-2 px-3 pt-1">
            <Toggle bind:checked={exportEncrypted} label="Encrypt the CSV file" name="encrypted" />
            {#if exportEncrypted}
              <label>
                <span class="sr-only">Password for the CSV file</span>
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
          </div>
          <button class="menu-item"><Download aria-hidden="true" size={16} /> CSV file</button>
        </form>
      </Menu>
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

  <div class="flex flex-wrap items-center gap-x-2 gap-y-2">
    <span class="flex items-center gap-1">
      {#if data.period.kind === "month"}
        <a
          aria-label="Previous month"
          class="btn btn-ghost btn-icon btn-sm"
          href={atMonth(shiftMonth(data.period.month, -1))}
          title="Previous month"
        >
          <ChevronLeft aria-hidden="true" size={18} />
        </a>
      {:else}
        <span aria-hidden="true" class="btn btn-icon btn-sm invisible"></span>
      {/if}
      <h2 class="min-w-32 text-center" aria-live="polite">{periodName}</h2>
      {#if data.period.kind === "month"}
        <a
          aria-label="Next month"
          class="btn btn-ghost btn-icon btn-sm"
          href={atMonth(shiftMonth(data.period.month, 1))}
          title="Next month"
        >
          <ChevronRight aria-hidden="true" size={18} />
        </a>
      {:else}
        <span aria-hidden="true" class="btn btn-icon btn-sm invisible"></span>
      {/if}
    </span>
    <Menu align="start" class="chip h-8 gap-1.5 px-3 text-sm" label="Period">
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
            onclick={(event) =>
              event.currentTarget.closest<HTMLElement>("[popover]")?.hidePopover()}
          >
            <span class="flex-1">{preset.label}</span>
            {#if preset.current}<Check aria-hidden="true" size={16} />{/if}
          </a>
        {/each}
      </nav>
      <hr />
      <form action={list} class="flex flex-col gap-3 p-2" method="get">
        <p class="menu-label px-0">Custom range</p>
        {#each keep as [name, value] (name)}
          <input {name} type="hidden" {value} />
        {/each}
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

  <div class="flex flex-col gap-2">
    <form action={list} class="relative" method="get" role="search">
      {#each keep as [name, value] (name)}
        <input {name} type="hidden" {value} />
      {/each}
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
          extra={keep}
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
          extra={keep}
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
          extra={keep}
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
        <FilterChip
          extra={keep}
          filter={data.filter}
          keys={["min", "max"]}
          label="Amount"
          value={amountValue}
        >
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
              <li class="border-b border-line last:border-b-0" id="t{row.id}">
                {#if data.selecting}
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
        {#if filtered}
          <EmptyState
            description={data.period.kind === "all"
              ? "Nothing matches the search or filters."
              : `Nothing in ${periodName} matches the search or filters.`}
            icon={Search}
            title="No matches"
          >
            {#snippet action()}
              <Button
                href={href({
                  ...data.filter,
                  q: "",
                  min: "",
                  max: "",
                  type: "",
                  category_id: [],
                  tags: []
                })}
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

  {#if data.selecting && days.length}
    <form
      action="{actionQuery}/categorise"
      aria-label="Change the selected transactions"
      class="sticky bottom-20 z-10 card flex flex-wrap items-center gap-2 p-2 shadow-card lg:bottom-4"
      id="bulk"
      method="post"
      use:enhance={bulkSubmit}
    >
      <input name="return_to" type="hidden" value={returnTo} />
      {#if hydrated}
        <span aria-live="polite" class="px-2 text-sm font-medium tabular-nums">
          {selectedCount} selected{data.total > data.transactions.length
            ? ` of ${data.transactions.length} shown`
            : ""}
        </span>
        <Button
          class="min-w-24"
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
        <select bind:this={bulkCategory} class="input w-52" name="category_id">
          <option disabled selected value="">Set category...</option>
          <option value="none">Uncategorized</option>
          {#each bulkGroups as group (group.name)}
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
