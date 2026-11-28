<script module lang="ts">
  import type { Category, Tag, Transaction } from "#lib/api.ts";

  export type TransactionFormData = {
    tags: Tag[];
    categories: Category[];
    transaction?: Transaction;
  };

  export type TransactionFormResult =
    | {
        data?: Record<string, string | string[]>;
        errors?: { field: string; message: string }[];
        errorMsg?: string;
      }
    | null
    | undefined;
</script>

<script lang="ts">
  import type { ActionResult } from "$app/forms";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import TransactionFields from "#lib/components/TransactionFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import { transactionFromValues } from "#lib/utils/builders.ts";
  import { createForm, MESSAGES_ID } from "#lib/utils/forms.svelte.ts";
  import { todayIso } from "#lib/utils/period.ts";

  let {
    data,
    form,
    action,
    onDone,
    onCancel
  }: {
    data: TransactionFormData;
    form?: TransactionFormResult;
    action?: string;
    onDone?: (location: string) => void;
    onCancel?: () => void;
  } = $props();

  // svelte-ignore state_referenced_locally
  const messagesId = onDone ? "dialog-messages" : MESSAGES_ID;
  const editing = $derived(Boolean(data.transaction));

  let failure: TransactionFormResult = $state();
  const shown = $derived(failure ?? form);

  const handle = (result: ActionResult) => {
    if (!onDone) return false;
    if (result.type === "redirect") {
      onDone(result.location);
      return true;
    }
    if (result.type === "failure") {
      failure = result.data as TransactionFormResult;
      return true;
    }
    return false;
  };

  const saving = createForm({ messagesId, onResult: handle });
  const removing = createForm({ messagesId, onResult: handle });
</script>

<div class="flex flex-col gap-4">
  <Alerts form={shown} id={messagesId} />
  <form
    action={action ? `${action}${editing ? "?/save" : ""}` : editing ? "?/save" : undefined}
    class="flex flex-col items-center gap-6"
    method="post"
    use:enhance={saving.enhance}
  >
    <TransactionFields
      categories={data.categories}
      errors={shown?.errors}
      initial={shown?.data
        ? transactionFromValues(shown.data)
        : (data.transaction ?? { date: todayIso() })}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <div class="flex gap-3">
      {#if onCancel}
        <Button onclick={onCancel} type="button">Cancel</Button>
      {:else}
        <Button href={resolve("/transactions")}>Cancel</Button>
      {/if}
      <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
        {#if editing}
          {saving.pending ? "Saving..." : "Save"}
        {:else}
          {saving.pending ? "Adding..." : "Add"}
        {/if}
      </Button>
    </div>
  </form>
  {#if data.transaction}
    <form
      action="{action ?? ''}?/remove"
      class="flex justify-center"
      data-confirm="Delete the transaction {data.transaction.payee}?"
      method="post"
      use:enhance={removing.enhance}
    >
      <Button disabled={removing.pending} variant="danger">Delete transaction</Button>
    </form>
  {/if}
</div>
