<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import { createForm, fieldError } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const adding = createForm();
  const removing = createForm();
  const nameError = $derived(fieldError(form?.errors, "name"));
</script>

<svelte:head>
  <title>Tags · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-md flex-col gap-6 p-6">
  <h1 class="text-xl font-bold">Tags</h1>
  <Alerts {form} />

  <section aria-label="Your tags" class="panel">
    {#if data.tags.length === 0}
      <p class="text-slate-500">No tags yet. Add one below, or type it on a transaction.</p>
    {/if}
    <ul class="flex flex-col gap-1">
      {#each data.tags as tag (tag.id)}
        <li class="flex items-center justify-between rounded-xl px-3 py-2 font-semibold">
          {tag.name}
          <form
            action="?/remove"
            data-confirm="Delete the tag {tag.name}? It is removed from every transaction."
            method="post"
            use:enhance={removing.enhance}
          >
            <input name="id" type="hidden" value={tag.id} />
            <button
              aria-label="Delete tag {tag.name}"
              class="btn btn-ghost btn-sm"
              disabled={removing.pending}
            >
              ×
            </button>
          </form>
        </li>
      {/each}
    </ul>
  </section>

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
    <button aria-busy={adding.pending} class="btn btn-primary" disabled={adding.pending}>
      {adding.pending ? "Adding..." : "Add"}
    </button>
  </form>
</div>
