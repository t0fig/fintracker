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
  const removing = createForm();
</script>

<svelte:head>
  <title>Edit recurring transaction · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="Changes apply to the next occurrences. Transactions it already added stay as they are."
    title="Edit recurring transaction"
  />
  <Alerts form={form?.errors?.length ? { ...form, errors: [] } : form} />
  {#if form?.errors?.length}
    <p class="alert" role="alert">Check the highlighted fields.</p>
  {/if}
  <Card>
    <form action="?/save" class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
      <RepetitionFields
        categories={data.categories}
        errors={form?.errors}
        initial={form?.data ? repetitionFromValues(form.data) : data.repetition}
        payees={data.payees}
        tagSuggestions={data.tags.map((tag) => tag.name)}
      />
      <div
        class="sticky bottom-16 z-10 -mx-4 -mb-4 flex items-center gap-3 rounded-b-card border-t border-line bg-surface px-4 py-3 lg:bottom-0"
      >
        <Button disabled={removing.pending} form="recurring-delete" variant="danger">Delete</Button>
        <span class="flex-1"></span>
        <Button href={resolve("/recurring")}>Cancel</Button>
        <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
          {saving.pending ? "Saving..." : "Save"}
        </Button>
      </div>
    </form>
  </Card>
  <form
    action="?/remove"
    data-confirm="Delete the recurring transaction {data.repetition.transaction
      .payee}? Transactions it already created stay."
    hidden
    id="recurring-delete"
    method="post"
    use:enhance={removing.enhance}
  ></form>
</div>
