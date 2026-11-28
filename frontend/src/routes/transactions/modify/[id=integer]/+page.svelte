<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import TransactionForm from "#lib/components/TransactionForm.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();
</script>

<svelte:head>
  <title>Modify transaction · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Edit transaction" />
  <Card>
    <TransactionForm {data} {form} />
  </Card>
</div>
