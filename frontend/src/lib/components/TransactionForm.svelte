<script module lang="ts">
  import type { Category, Payee, Tag, Transaction } from "#lib/api.ts";

  export type TransactionFormData = {
    tags: Tag[];
    categories: Category[];
    payees: Payee[];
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
  import { Repeat } from "@lucide/svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import TransactionFields from "#lib/components/TransactionFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import { transactionFromValues } from "#lib/utils/builders.ts";
  import { createForm, MESSAGES_ID } from "#lib/utils/forms.svelte.ts";
  import { openDialog } from "#lib/utils/dialog.ts";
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

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  const messagesId = onDone ? "dialog-messages" : MESSAGES_ID;
  const editing = $derived(Boolean(data.transaction));

  let failure: TransactionFormResult = $state();
  const shown = $derived(failure ?? form);
  const formMessages = $derived(shown?.errors?.length ? { ...shown, errors: [] } : shown);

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
  <Alerts form={formMessages} id={messagesId} />
  {#if shown?.errors?.length}
    <p class="alert" role="alert">Check the highlighted fields.</p>
  {/if}
  <form
    action={action ? `${action}${editing ? "?/save" : ""}` : editing ? "?/save" : undefined}
    class="flex flex-col gap-5"
    method="post"
    use:enhance={saving.enhance}
  >
    <TransactionFields
      autofocus={Boolean(onDone) && !editing}
      categories={data.categories}
      errors={shown?.errors}
      initial={shown?.data
        ? transactionFromValues(shown.data)
        : (data.transaction ?? { date: todayIso() })}
      payees={data.payees}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <div
      class={[
        "sticky z-10 flex items-center gap-3 border-t border-line bg-surface py-3",
        onDone ? "-bottom-5 -mx-5 px-5" : "bottom-16 -mx-4 -mb-4 rounded-b-card px-4 lg:bottom-0"
      ]}
    >
      {#if data.transaction}
        <Button disabled={removing.pending} form="{id}-delete" variant="danger">Delete</Button>
        <Button
          aria-label="Make recurring"
          href="{resolve('/recurring/add')}?from={data.transaction.id}"
          onclick={openDialog}
          title="Make recurring"
          variant="ghost"
        >
          <Repeat aria-hidden="true" size={16} />
          <span class="hidden sm:inline">Make recurring</span>
        </Button>
      {/if}
      <span class="flex-1"></span>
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
      data-confirm="Delete the transaction {data.transaction.payee}?"
      hidden
      id="{id}-delete"
      method="post"
      use:enhance={removing.enhance}
    ></form>
  {/if}
</div>
