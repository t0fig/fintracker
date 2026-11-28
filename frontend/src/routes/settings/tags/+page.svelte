<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import { Tags, X } from "@lucide/svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import EmptyState from "#lib/ui/EmptyState.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm, fieldError } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const adding = createForm();
  const removing = createForm();
  const nameError = $derived(fieldError(form?.errors, "name"));
</script>

<svelte:head>
  <title>Tags · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader title="Tags" />
  <Alerts {form} />

  <Card aria-label="Your tags">
    {#if data.tags.length === 0}
      <EmptyState
        description="Add one below, or type it on a transaction."
        icon={Tags}
        title="No tags yet"
      />
    {/if}
    <ul class="flex flex-col gap-1">
      {#each data.tags as tag (tag.id)}
        <li class="flex items-center justify-between rounded-card px-3 py-2 font-medium">
          {tag.name}
          <form
            action="?/remove"
            data-confirm="Delete the tag {tag.name}? It is removed from every transaction."
            method="post"
            use:enhance={removing.enhance}
          >
            <input name="id" type="hidden" value={tag.id} />
            <IconButton
              disabled={removing.pending}
              icon={X}
              label="Delete tag {tag.name}"
              size="sm"
            />
          </form>
        </li>
      {/each}
    </ul>
  </Card>

  <form
    action="?/add"
    class="flex items-end justify-center gap-3"
    method="post"
    use:enhance={adding.enhance}
  >
    <label class="w-64">
      <span class="field-label">New tag</span>
      <input
        aria-describedby={nameError ? "tag-name-error" : undefined}
        aria-invalid={Boolean(nameError)}
        class="input w-full"
        maxlength={MAX_TEXT}
        name="name"
        required
        type="text"
        value={form?.data?.name ?? ""}
      />
      <FieldMessage id="tag-name-error" message={nameError} />
    </label>
    <Button aria-busy={adding.pending} disabled={adding.pending} variant="primary">
      {adding.pending ? "Adding..." : "Add"}
    </Button>
  </form>
</div>
