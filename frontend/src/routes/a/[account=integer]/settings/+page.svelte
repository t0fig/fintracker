<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { ArrowUpDown, ChevronDown, ChevronRight, ChevronUp, Plus } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import TagRow from "#lib/components/TagRow.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { groupCategories } from "#lib/utils/categories.ts";
  import { openDialog } from "#lib/utils/dialog.ts";
  import { createForm, fieldError } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const account = $derived(data.activeAccount);
  const accountId = $derived(String(data.activeAccount.id));
  const currency = $derived(account.currency);
  const groups = $derived(groupCategories(data.categories));
  const moving = createForm({ focusMessages: false });
  const adding = createForm();
  const tagNameError = $derived(
    form && "errors" in form ? fieldError(form.errors, "name") : undefined
  );
  const failure = $derived(form && "errorMsg" in form && !("renaming" in form) ? form : undefined);
  const mergeTag = $derived(form && "mergeTag" in form ? form.mergeTag : undefined);
  const renamingId = $derived(form && "renaming" in form ? form.renaming : data.renaming);
  const deleteAsked = $derived(form && "confirmDelete" in form ? form.confirmDelete : undefined);
  const sections = [
    { id: "account", label: "Account" },
    { id: "tags", label: "Tags" },
    { id: "categories", label: "Categories" }
  ];
</script>

<svelte:head>
  <title>Settings · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader title="Settings" />
  <nav aria-label="Sections" class="-mt-2 flex gap-2">
    {#each sections as section (section.id)}
      <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- an anchor on this page -->
      <a class="chip h-8 px-3 text-sm" href="#{section.id}">{section.label}</a>
    {/each}
  </nav>
  <Alerts form={failure} />

  <section aria-labelledby="account" class="flex flex-col gap-2">
    <h2 class="scroll-mt-20" id="account">Account</h2>
    <Card class="flex flex-wrap items-center gap-3">
      <span class="min-w-0 flex-1">
        <span class="block font-semibold">{account.name}</span>
        <span class="block text-sm text-muted">Amounts shown in {account.currency}</span>
      </span>
      <Button
        href="{resolve('/accounts/[id=integer]', {
          id: accountId
        })}?from={encodeURIComponent(`/a/${accountId}/settings`)}"
        onclick={openDialog}
      >
        Edit
      </Button>
      <Button href={resolve("/accounts/new")} onclick={openDialog}>
        <Plus aria-hidden="true" size={16} /> Add account
      </Button>
    </Card>
  </section>

  <section aria-labelledby="tags" class="flex flex-col gap-2">
    <h2 class="scroll-mt-20" id="tags">Tags</h2>
    <p class="-mt-1 text-sm text-muted">
      Labels across categories, added by typing them on a transaction.
    </p>
    <Card class="p-0">
      {#if data.tags.length}
        <ul class="divide-y divide-line">
          {#each data.tags as tag (tag.id)}
            <TagRow
              deleteAsked={deleteAsked === String(tag.id)}
              error={renamingId === String(tag.id) && form && "errorMsg" in form
                ? form.errorMsg
                : undefined}
              mergeName={mergeTag?.id === String(tag.id) ? mergeTag.name : undefined}
              renamingAsked={renamingId === String(tag.id)}
              {tag}
            />
          {/each}
        </ul>
      {:else}
        <p class="px-4 py-3 text-sm text-muted">No tags yet.</p>
      {/if}
      <form
        action="?/addTag"
        class="flex flex-wrap items-start gap-2 border-t border-line px-4 py-3"
        method="post"
        use:enhance={adding.enhance}
      >
        <label class="min-w-0 flex-1">
          <span class="sr-only">New tag</span>
          <input
            aria-describedby={tagNameError ? "tag-name-error" : undefined}
            aria-invalid={Boolean(tagNameError)}
            class="input w-full py-1.5"
            maxlength={MAX_TEXT}
            name="name"
            placeholder="New tag"
            required
            type="text"
          />
          <FieldMessage id="tag-name-error" message={tagNameError} />
        </label>
        <Button aria-busy={adding.pending} disabled={adding.pending}>Add tag</Button>
      </form>
    </Card>
  </section>

  <section aria-labelledby="categories" class="flex flex-col gap-2">
    <div class="flex flex-wrap items-center gap-2">
      <h2 class="flex-1 scroll-mt-20" id="categories">Categories</h2>
      {#if data.reordering}
        <Button
          class="min-w-24"
          href="{resolve('/a/[account=integer]/settings', { account: accountId })}#categories"
          variant="primary"
        >
          Done
        </Button>
      {:else}
        <Button
          class="min-w-24"
          href="{resolve('/a/[account=integer]/settings', {
            account: accountId
          })}?reorder=1#categories"
        >
          <ArrowUpDown aria-hidden="true" size={16} /> Reorder
        </Button>
        <Button
          href={resolve("/a/[account=integer]/settings/categories/new", { account: accountId })}
          onclick={openDialog}
          variant="primary"
        >
          Add category
        </Button>
      {/if}
    </div>
    <p class="-mt-1 text-sm text-muted">
      {data.reordering
        ? "Move categories up or down within their group. Pickers show them in this order."
        : "Spending this month is shown next to each spending category."}
    </p>
    {#each groups as group (group.name)}
      <Card aria-labelledby="group-{group.name}" class="p-0">
        <h3
          class="border-b border-line bg-subtle px-4 py-1.5 text-xs font-medium text-muted first:rounded-t-card"
          id="group-{group.name}"
        >
          {group.name}
        </h3>
        <ul>
          {#each group.categories as category, index (category.id)}
            <li
              class="scroll-mt-24 border-b border-line last:border-b-0"
              id="category-{category.id}"
            >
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
                      disabled={index === 0}
                      icon={ChevronUp}
                      label="Move {category.name} up"
                      name="direction"
                      value="up"
                    />
                    <IconButton
                      disabled={index === group.categories.length - 1}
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
                  href={resolve("/a/[account=integer]/settings/categories/[id=integer]", {
                    account: accountId,
                    id: String(category.id)
                  })}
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
                      {group.name === "Income" ? "" : "Income"}
                    {:else}
                      Transfer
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
  </section>
</div>
