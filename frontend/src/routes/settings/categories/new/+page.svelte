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

  const adding = createForm();
</script>

<svelte:head>
  <title>New category · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="New category" />
  <Alerts form={form?.errors?.length ? { ...form, errors: [] } : form} />
  <Card>
    <form class="flex flex-col gap-5" method="post" use:enhance={adding.enhance}>
      <CategoryFields errors={form?.errors} groups={data.groups} initial={form?.data ?? {}} />
      <div class="flex justify-end gap-3 border-t border-line pt-4">
        <Button href={resolve("/settings/categories")}>Cancel</Button>
        <Button aria-busy={adding.pending} disabled={adding.pending} variant="primary">
          {adding.pending ? "Adding..." : "Add category"}
        </Button>
      </div>
    </form>
  </Card>
</div>
