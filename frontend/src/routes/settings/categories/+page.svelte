<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { ArrowUpDown, ChevronDown, ChevronRight, ChevronUp, Shapes } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { groupCategories } from "#lib/utils/categories.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { savedNotice } from "#lib/utils/notice.svelte.ts";
  import { openDialog } from "#lib/utils/dialog.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice({
    added: "Category added.",
    modified: "Category saved.",
    deleted: "Category deleted."
  });
  const groups = $derived(groupCategories(data.categories));
  const currency = $derived(page.data.currentAccount?.currency ?? "USD");
  const moving = createForm();
</script>

<svelte:head>
  <title>Categories · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Categories">
    {#snippet actions()}
      {#if data.reordering}
        <Button href={resolve("/settings/categories")} variant="primary">Done</Button>
      {:else}
        <Button href="{resolve('/settings/categories')}?reorder=1">
          <ArrowUpDown aria-hidden="true" size={16} /> Reorder
        </Button>
        <Button href={resolve("/settings/categories/new")} onclick={openDialog} variant="primary">
          Add category
        </Button>
      {/if}
    {/snippet}
  </PageHeader>
  <p class="-mt-2 text-sm text-muted">
    {data.reordering
      ? "Move categories up or down within their group. Pickers show them in this order."
      : "Spending this month is shown next to each expense category."}
  </p>
  <Alerts form={form ?? notice.current} />

  {#if groups.length === 0}
    <Card>
      <EmptyState
        description="Transactions without a category count as Uncategorized."
        icon={Shapes}
        title="No categories"
      />
    </Card>
  {/if}
  {#each groups as group (group.name)}
    <Card aria-labelledby="group-{group.name}" class="p-0">
      <h2
        class="border-b border-line bg-subtle px-4 py-1.5 text-xs font-medium text-muted first:rounded-t-card"
        id="group-{group.name}"
      >
        {group.name}
      </h2>
      <ul>
        {#each group.categories as category, index (category.id)}
          <li class="border-b border-line last:border-b-0">
            {#if data.reordering}
              <div class="flex min-h-12 items-center gap-3 px-4 py-1.5">
                <CategoryIcon {category} size="sm" />
                <span class="flex-1 font-medium">{category.name}</span>
                <form
                  action="?/move&reorder=1"
                  class="flex"
                  method="post"
                  use:enhance={moving.enhance}
                >
                  <input name="id" type="hidden" value={category.id} />
                  <IconButton
                    disabled={moving.pending || index === 0}
                    icon={ChevronUp}
                    label="Move {category.name} up"
                    name="direction"
                    value="up"
                  />
                  <IconButton
                    disabled={moving.pending || index === group.categories.length - 1}
                    icon={ChevronDown}
                    label="Move {category.name} down"
                    name="direction"
                    value="down"
                  />
                </form>
              </div>
            {:else}
              <a
                aria-label="Edit {category.name}"
                class="flex min-h-12 items-center gap-3 px-4 py-1.5 hover:bg-subtle focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-accent"
                href={resolve("/settings/categories/[id=integer]", { id: String(category.id) })}
                onclick={openDialog}
              >
                <CategoryIcon {category} size="sm" />
                <span class="flex-1 font-medium">{category.name}</span>
                <span class="text-sm text-muted">
                  {#if category.kind === "expense"}
                    {#if data.spending[category.id]}
                      <Amount amount={data.spending[category.id]} {currency} />
                    {/if}
                  {:else if category.kind === "income"}
                    Income
                  {:else}
                    Not counted
                  {/if}
                </span>
                <ChevronRight aria-hidden="true" class="text-muted" size={16} />
              </a>
            {/if}
          </li>
        {/each}
      </ul>
    </Card>
  {/each}
</div>
