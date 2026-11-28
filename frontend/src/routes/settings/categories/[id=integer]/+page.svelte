<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import CategoryFields from "#lib/components/CategoryFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
</script>

<svelte:head>
  <title>Edit {data.category.name} · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader title="Edit category" />
  <Alerts {form} />
  <form class="card flex flex-col gap-6" method="post" use:enhance={saving.enhance}>
    <CategoryFields
      errors={form?.errors}
      groups={data.groups}
      initial={form?.data ?? data.category}
    />
    <div class="flex gap-3">
      <Button href={resolve("/settings/categories")}>Cancel</Button>
      <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
        {saving.pending ? "Saving..." : "Save"}
      </Button>
    </div>
  </form>
</div>
