<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import Button from "#lib/ui/Button.svelte";
  import TransactionFields from "#lib/components/TransactionFields.svelte";
  import { transactionFromValues } from "#lib/utils/builders.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
  const removing = createForm();
</script>

<svelte:head>
  <title>Modify transaction · Fintracker</title>
</svelte:head>

<div class="flex flex-col gap-4 p-6">
  <h1 class="text-center text-xl font-bold">Modify transaction</h1>
  <Alerts {form} />
  <form
    action="?/save"
    class="card flex flex-col items-center gap-6"
    method="post"
    use:enhance={saving.enhance}
  >
    <TransactionFields
      categories={data.categories}
      errors={form?.errors}
      initial={form?.data ? transactionFromValues(form.data) : data.transaction}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <div class="flex gap-3">
      <Button href={resolve("/transactions")}>Cancel</Button>
      <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
        {saving.pending ? "Saving..." : "Save"}
      </Button>
    </div>
  </form>
  <form
    action="?/remove"
    class="flex justify-center"
    data-confirm="Delete the transaction {data.transaction.payee}?"
    method="post"
    use:enhance={removing.enhance}
  >
    <Button disabled={removing.pending} variant="danger">Delete transaction</Button>
  </form>
</div>
