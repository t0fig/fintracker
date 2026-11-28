<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import Button from "#lib/ui/Button.svelte";
  import RepetitionFields from "#lib/components/RepetitionFields.svelte";
  import { repetitionFromValues } from "#lib/utils/builders.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
</script>

<svelte:head>
  <title>New scheduled transaction · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-6">
  <h1 class="text-center text-xl font-bold">New scheduled transaction</h1>
  <Alerts {form} />
  <form class="card flex flex-col items-center gap-6" method="post" use:enhance={saving.enhance}>
    <RepetitionFields
      categories={data.categories}
      errors={form?.errors}
      initial={form?.data ? repetitionFromValues(form.data) : {}}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <div class="flex gap-3">
      <Button href={resolve("/repetitions")}>Cancel</Button>
      <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
        {saving.pending ? "Adding..." : "Add"}
      </Button>
    </div>
  </form>
</div>
