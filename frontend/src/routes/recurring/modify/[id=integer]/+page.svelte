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

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Edit recurring transaction" />
  <Alerts {form} />
  <Card>
    <form
      action="?/save"
      class="flex flex-col items-center gap-6"
      method="post"
      use:enhance={saving.enhance}
    >
      <RepetitionFields
        categories={data.categories}
        errors={form?.errors}
        initial={form?.data ? repetitionFromValues(form.data) : data.repetition}
        tagSuggestions={data.tags.map((tag) => tag.name)}
      />
      <div class="flex gap-3">
        <Button href={resolve("/recurring")}>Cancel</Button>
        <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
          {saving.pending ? "Saving..." : "Save"}
        </Button>
      </div>
    </form>
  </Card>
  <form
    action="?/remove"
    class="flex justify-center"
    data-confirm="Delete the recurring transaction {data.repetition.transaction
      .payee}? Transactions it already created stay."
    method="post"
    use:enhance={removing.enhance}
  >
    <Button disabled={removing.pending} variant="danger">Delete recurring transaction</Button>
  </form>
</div>
