<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import RepetitionFields from "#lib/components/RepetitionFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { repetitionFromValues } from "#lib/utils/builders.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
</script>

<svelte:head>
  <title>New recurring transaction · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description={data.from ? `Repeats ${data.from}. Check the schedule before adding.` : undefined}
    title="New recurring transaction"
  />
  <Alerts form={form?.errors?.length ? { ...form, errors: [] } : form} />
  {#if form?.errors?.length}
    <p class="alert" role="alert">Check the highlighted fields.</p>
  {/if}
  <Card>
    <form class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
      <RepetitionFields
        categories={data.categories}
        errors={form?.errors}
        initial={form?.data ? repetitionFromValues(form.data) : data.initial}
        payees={data.payees}
        tagSuggestions={data.tags.map((tag) => tag.name)}
      />
      <div
        class="sticky bottom-16 z-10 -mx-4 -mb-4 flex justify-end gap-3 rounded-b-card border-t border-line bg-surface px-4 py-3 lg:bottom-0"
      >
        <Button href={resolve("/recurring")}>Cancel</Button>
        <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
          {saving.pending ? "Adding..." : "Add"}
        </Button>
      </div>
    </form>
  </Card>
</div>
