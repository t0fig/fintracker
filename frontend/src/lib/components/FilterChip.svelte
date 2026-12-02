<script lang="ts">
  import type { Snippet } from "svelte";
  import { ChevronDown, X } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import type { Filter, FilterKey } from "#lib/utils/filters.ts";
  import { filterEntries, filterQuery } from "#lib/utils/filters.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";

  let {
    label,
    value,
    keys,
    filter,
    extra = [],
    children
  }: {
    label: string;
    value?: string;
    keys: FilterKey[];
    filter: Filter;
    extra?: [string, string][];
    children: Snippet;
  } = $props();

  const id = $props.id();
  const cleared = $derived(
    new URLSearchParams([...filterQuery(filter, keys), ...extra]).toString()
  );
  const kept = $derived([...filterEntries(filter, keys), ...extra]);
</script>

<span class="inline-flex shrink-0 items-stretch whitespace-nowrap">
  <button
    class={["chip h-8 gap-1.5 px-3 text-sm", value && "chip-selected", value && "rounded-r-none"]}
    popovertarget="{id}-panel"
    style:anchor-name="--{id}"
    type="button"
  >
    <span>
      {label}{#if value}<span class="font-semibold">: {value}</span>{/if}
    </span>
    <ChevronDown aria-hidden="true" size={14} />
  </button>
  {#if value}
    <!-- eslint-disable svelte/no-navigation-without-resolve -- resolved, plus a query -->
    <a
      aria-label="Clear {label.toLowerCase()} filter"
      class="chip chip-selected h-8 rounded-l-none border-l border-l-surface px-2"
      href={resolve("/a/[account=integer]/transactions", { account: pageAccount() }) +
        (cleared ? `?${cleared}` : "")}
    >
      <X aria-hidden="true" size={14} />
    </a>
    <!-- eslint-enable svelte/no-navigation-without-resolve -->
  {/if}
</span>
<div class="menu menu-start p-3" id="{id}-panel" popover style:position-anchor="--{id}">
  <form
    action={resolve("/a/[account=integer]/transactions", { account: pageAccount() })}
    class="flex flex-col gap-3"
    method="get"
  >
    {#each kept as [name, keptValue], index (index)}
      <input {name} type="hidden" value={keptValue} />
    {/each}
    {@render children()}
    <button class="btn btn-primary btn-sm self-start">Apply</button>
  </form>
</div>
