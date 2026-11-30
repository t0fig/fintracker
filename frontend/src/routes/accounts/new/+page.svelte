<script lang="ts">
  import type { ActionData } from "./$types";
  import AccountForm from "#lib/components/AccountForm.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";

  let { form }: { form: ActionData } = $props();
</script>

<svelte:head>
  <title>Add account · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Add account" />
  <Card>
    <AccountForm data={{}} {form} />
  </Card>
</div>
