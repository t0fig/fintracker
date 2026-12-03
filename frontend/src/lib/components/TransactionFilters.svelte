<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { Search } from "@lucide/svelte";
  import type { Category, Tag } from "#lib/api.ts";
  import FilterChip from "#lib/components/FilterChip.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import { groupCategories } from "#lib/utils/categories.ts";
  import { filterEntries, type Filter } from "#lib/utils/filters.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import { amountFilterLabel, categoryFilterLabel } from "#lib/utils/transactionList.ts";

  let {
    account,
    filter,
    keep,
    categories,
    tags,
    currency
  }: {
    account: string;
    filter: Filter;
    keep: [string, string][];
    categories: Category[];
    tags: Tag[];
    currency: string;
  } = $props();
</script>

<div class="flex flex-col gap-2">
  <form
    action={resolve("/a/[account=integer]/transactions", { account })}
    class="relative"
    method="get"
    role="search"
  >
    {#each keep as [name, value] (name)}
      <input {name} type="hidden" {value} />
    {/each}
    {#each filterEntries(filter, ["q"]) as [name, value], index (index)}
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
      value={filter.q}
    />
  </form>
  <div
    class="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1 sm:mx-0 sm:overflow-visible sm:px-0 sm:pb-0"
  >
    {#key page.url.search}
      <FilterChip
        extra={keep}
        {filter}
        keys={["category_id"]}
        label="Category"
        value={categoryFilterLabel(filter.category_id, categories)}
      >
        <fieldset class="flex max-h-72 flex-col gap-1 overflow-y-auto">
          <legend class="field-label">Categories</legend>
          <label class="flex items-center gap-2">
            <input
              checked={filter.category_id.includes("none")}
              class="rounded"
              name="category_id"
              type="checkbox"
              value="none"
            />
            Uncategorized
          </label>
          {#each groupCategories(categories) as group (group.name)}
            <p class="mt-1 text-xs text-muted">{group.name}</p>
            {#each group.categories as category (category.id)}
              <label class="flex items-center gap-2">
                <input
                  checked={filter.category_id.includes(String(category.id))}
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
        {filter}
        keys={["type"]}
        label="Type"
        value={filter.type ? TYPE_LABELS[filter.type] : undefined}
      >
        <RadioGroup
          legend="Type"
          name="type"
          options={[
            { value: "", label: "Any" },
            { value: "income", label: TYPE_LABELS.income },
            { value: "expense", label: TYPE_LABELS.expense }
          ]}
          value={filter.type}
        />
      </FilterChip>
      <FilterChip
        extra={keep}
        {filter}
        keys={["tags"]}
        label="Tags"
        value={filter.tags.length ? filter.tags.join(", ") : undefined}
      >
        <TagInput
          label="Tags, all required"
          name="tags"
          onlySuggestions
          suggestions={tags.map((tag) => tag.name)}
          value={[...filter.tags]}
        />
      </FilterChip>
      <FilterChip
        extra={keep}
        {filter}
        keys={["min", "max"]}
        label="Amount"
        value={amountFilterLabel(filter.min, filter.max, currency)}
      >
        <label>
          <span class="field-label">Minimum amount</span>
          <input
            class="input w-40"
            min="0"
            name="min"
            step="0.01"
            type="number"
            value={filter.min}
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
            value={filter.max}
          />
        </label>
      </FilterChip>
    {/key}
  </div>
</div>
