<script lang="ts">
  import { resolve } from "$app/paths";
  import { CalendarRange, Check, ChevronDown } from "@lucide/svelte";
  import Menu from "#lib/ui/Menu.svelte";
  import { filterEntries, type Filter } from "#lib/utils/filters.ts";
  import type { Period } from "#lib/utils/period.ts";
  import { listQuery, periodPresets } from "#lib/utils/transactionList.ts";

  let {
    account,
    period,
    filter,
    thisMonth,
    keep
  }: {
    account: string;
    period: Period;
    filter: Filter;
    thisMonth: string;
    keep: [string, string][];
  } = $props();

  const list = $derived(resolve("/a/[account=integer]/transactions", { account }));
  const href = (target: Filter) => {
    const query = listQuery(target, keep);
    return list + (query ? `?${query}` : "");
  };
  const presets = $derived(periodPresets(period, filter, thisMonth));
</script>

<!-- eslint-disable svelte/no-navigation-without-resolve -- href() resolves, then adds a query -->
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
        href={href(preset.filter)}
        onclick={(event) => event.currentTarget.closest<HTMLElement>("[popover]")?.hidePopover()}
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
    {#each filterEntries(filter, ["month", "start", "end"]) as [name, value], index (index)}
      <input {name} type="hidden" {value} />
    {/each}
    <label>
      <span class="field-label">Start date</span>
      <input
        class="input w-full"
        name="start"
        type="date"
        value={period.kind === "all" ? "" : period.start}
      />
    </label>
    <label>
      <span class="field-label">End date</span>
      <input
        class="input w-full"
        name="end"
        type="date"
        value={period.kind === "all" ? "" : period.end}
      />
    </label>
    <button class="btn btn-primary btn-sm self-start">Show range</button>
  </form>
</Menu>
