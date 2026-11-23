<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "$lib/components/Alerts.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const tags = $derived(data.tags ?? []);
</script>

<div class="mx-auto flex max-w-md flex-col gap-6 p-6">
  <section aria-labelledby="tags-heading" class="panel">
    <h1 class="mb-3 text-lg font-bold" id="tags-heading">Tags</h1>
    {#if tags.length === 0}
      <p class="text-slate-500">No tags yet.</p>
    {/if}
    <ul class="flex flex-col gap-1">
      {#each tags as tag (tag.id)}
        <li class="flex items-center justify-between rounded-xl px-3 py-2 font-semibold">
          {tag.name}
          <form action="?/remove" method="post" use:enhance>
            <input name="id" type="hidden" value={tag.id} />
            <button aria-label="Delete tag {tag.name}" class="btn btn-ghost btn-sm">×</button>
          </form>
        </li>
      {/each}
    </ul>
  </section>

  <form action="?/add" class="flex items-end justify-center gap-3" method="post" use:enhance>
    <label class="w-64">
      <span class="field-label">New tag</span>
      <input
        class="input w-full {form?.errorFields?.includes('name') ? 'input-error' : ''}"
        name="name"
        type="text"
        value={form?.data?.name ?? ""}
      />
    </label>
    <button class="btn btn-primary" type="submit">Add</button>
  </form>

  <Alerts {data} {form} />
</div>
