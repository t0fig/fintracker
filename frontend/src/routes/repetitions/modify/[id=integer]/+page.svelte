<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import RepetitionFields from "#lib/components/RepetitionFields.svelte";
  import { repetitionFromValues } from "#lib/utils/builders.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
</script>

<svelte:head>
  <title>Modify scheduled transaction · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-6">
  <h1 class="text-center text-xl font-bold">Modify scheduled transaction</h1>
  <Alerts {form} />
  <form class="panel flex flex-col items-center gap-6" method="post" use:enhance={saving.enhance}>
    <RepetitionFields
      errors={form?.errors}
      initial={form?.data ? repetitionFromValues(form.data) : data.repetition}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <div class="flex gap-3">
      <a class="btn btn-ghost" href={resolve("/repetitions")}>Cancel</a>
      <button aria-busy={saving.pending} class="btn btn-primary" disabled={saving.pending}>
        {saving.pending ? "Saving..." : "Save"}
      </button>
    </div>
  </form>
</div>
