<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import RecurringForm from "#lib/components/RecurringForm.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();
</script>

<svelte:head>
  <title>Edit recurring transaction · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="Changes apply to the next occurrences. Transactions it already added stay as they are."
    title="Edit recurring transaction"
  />
  <Card>
    <RecurringForm {data} {form} />
  </Card>
</div>
