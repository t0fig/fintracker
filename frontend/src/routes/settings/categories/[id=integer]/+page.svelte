<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import CategoryFields from "#lib/components/CategoryFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
  const removing = createForm();
</script>

<svelte:head>
  <title>Edit {data.category.name} · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Edit category" />
  <Alerts form={form?.errors?.length ? { ...form, errors: [] } : form} />
  <Card>
    <form action="?/save" class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
      <CategoryFields
        errors={form?.errors}
        groups={data.groups}
        initial={form?.data ?? data.category}
      />
      <div class="flex items-center gap-3 border-t border-line pt-4">
        <Button disabled={removing.pending} form="category-delete" variant="danger">Delete</Button>
        <span class="flex-1"></span>
        <Button href={resolve("/settings/categories")}>Cancel</Button>
        <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
          {saving.pending ? "Saving..." : "Save"}
        </Button>
      </div>
    </form>
  </Card>
  <form
    action="?/remove"
    data-confirm="Delete the category {data.category.name}? Its transactions become uncategorised."
    hidden
    id="category-delete"
    method="post"
    use:enhance={removing.enhance}
  ></form>
</div>
