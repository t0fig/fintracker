<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { ChevronDown, ChevronUp, Shapes, X } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import CategoryFields from "#lib/components/CategoryFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { groupCategories } from "#lib/utils/categories.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { KIND_LABELS } from "#lib/utils/labels.ts";
  import { savedNotice } from "#lib/utils/notice.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const notice = savedNotice({ modified: "Category saved." });
  const groups = $derived(groupCategories(data.categories));
  const adding = createForm();
  const moving = createForm();
  const removing = createForm();
</script>

<svelte:head>
  <title>Categories · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader
    description="Each transaction can have one. Deleting a category leaves its transactions uncategorised."
    title="Categories"
  />
  <Alerts form={form ?? notice.current} />

  <Card aria-label="Your categories" class="flex flex-col gap-4">
    {#if groups.length === 0}
      <EmptyState
        description="Add one below. Transactions without a category count as Uncategorised."
        icon={Shapes}
        title="No categories"
      />
    {/if}
    {#each groups as group (group.name)}
      <section aria-labelledby="group-{group.name}">
        <h2 class="mb-1 text-xs font-medium text-muted uppercase" id="group-{group.name}">
          {group.name}
        </h2>
        <ul class="flex flex-col">
          {#each group.categories as category, index (category.id)}
            <li class="flex items-center gap-3 rounded-card px-2 py-1.5 hover:bg-subtle">
              <CategoryIcon {category} />
              <span class="flex-1">
                <span class="font-medium">{category.name}</span>
                <span class="block text-xs text-muted">{KIND_LABELS[category.kind]}</span>
              </span>
              <form action="?/move" class="flex" method="post" use:enhance={moving.enhance}>
                <input name="id" type="hidden" value={category.id} />
                <IconButton
                  disabled={moving.pending || index === 0}
                  icon={ChevronUp}
                  label="Move {category.name} up"
                  name="direction"
                  size="sm"
                  value="up"
                />
                <IconButton
                  disabled={moving.pending || index === group.categories.length - 1}
                  icon={ChevronDown}
                  label="Move {category.name} down"
                  name="direction"
                  size="sm"
                  value="down"
                />
              </form>
              <Button
                aria-label="Edit {category.name}"
                href={resolve("/settings/categories/[id=integer]", { id: String(category.id) })}
                size="sm"
              >
                Edit
              </Button>
              <form
                action="?/remove"
                data-confirm="Delete the category {category.name}? Its transactions become uncategorised."
                method="post"
                use:enhance={removing.enhance}
              >
                <input name="id" type="hidden" value={category.id} />
                <IconButton
                  disabled={removing.pending}
                  icon={X}
                  label="Delete {category.name}"
                  size="sm"
                />
              </form>
            </li>
          {/each}
        </ul>
      </section>
    {/each}
  </Card>

  <Card aria-labelledby="new-category-heading">
    <h2 class="mb-4" id="new-category-heading">New category</h2>
    <form class="flex flex-col gap-4" method="post" use:enhance={adding.enhance}>
      {#key data.categories.length}
        <CategoryFields
          errors={form?.errors}
          groups={groups.map((group) => group.name)}
          initial={form?.errors ? form.data : {}}
        />
      {/key}
      <div>
        <Button
          aria-busy={adding.pending}
          disabled={adding.pending}
          formaction="?/add"
          variant="primary"
        >
          {adding.pending ? "Adding..." : "Add category"}
        </Button>
      </div>
    </form>
  </Card>
</div>
