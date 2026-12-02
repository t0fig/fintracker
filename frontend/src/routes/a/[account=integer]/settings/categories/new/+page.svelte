<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import CategoryForm from "#lib/components/CategoryForm.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();
</script>

<svelte:head>
  <title>Add category · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Add category" />
  <Card>
    <CategoryForm {data} {form} />
  </Card>
</div>
