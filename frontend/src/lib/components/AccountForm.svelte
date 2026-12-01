<script module lang="ts">
  import type { Account } from "#lib/api.ts";

  export type AccountFormData = { account?: Account; from?: string };
</script>

<script lang="ts">
  import { enhance } from "$app/forms";
  import { page } from "$app/state";
  import AccountFields from "#lib/components/AccountFields.svelte";
  import Alerts from "#lib/components/Alerts.svelte";
  import FormFooter from "#lib/components/FormFooter.svelte";
  import { createForm, dialogForm, MESSAGES_ID } from "#lib/utils/forms.svelte.ts";

  type Result =
    | {
        data?: Record<string, string | string[]>;
        errors?: { field: string; message: string }[];
        errorMsg?: string;
      }
    | null
    | undefined;

  let {
    data,
    form,
    action,
    onDone,
    onCancel
  }: {
    data: AccountFormData;
    form?: Result;
    action?: string;
    onDone?: (location: string) => void;
    onCancel?: () => void;
  } = $props();

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  const messagesId = onDone ? "dialog-messages" : MESSAGES_ID;
  const editing = $derived(Boolean(data.account));
  const result = dialogForm<Result>(() => onDone);
  const shown = $derived(result.failure ?? form);
  const saving = createForm({ messagesId, onResult: result.onResult });
  const removing = createForm({ messagesId, onResult: result.onResult });
  const only = $derived((page.data.accounts?.length ?? 0) <= 1);
  const value = (key: string, fallback: string) => {
    const entry = shown?.data?.[key];
    return typeof entry === "string" ? entry : fallback;
  };
  const from = $derived(data.from ? `&from=${encodeURIComponent(data.from)}` : "");
  const target = $derived(editing ? `${action ?? ""}?/save${from}` : action);
</script>

<div class="flex flex-col gap-4">
  {#if !onDone}
    <Alerts form={shown?.errors?.length ? { ...shown, errors: [] } : shown} id={messagesId} />
  {/if}
  <form action={target} class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
    {#if !editing}
      <p class="text-sm text-muted">
        A separate ledger with its own categories, tags and recurring transactions. You switch to it
        once it is added.
      </p>
    {/if}
    <AccountFields
      currency={value("currency", data.account?.currency ?? "USD")}
      errors={shown?.errors}
      name={value("name", data.account?.name ?? "")}
    />
    {#if editing}
      <p class="text-sm text-muted">
        {only
          ? "This is your only account, so it cannot be deleted."
          : "Deleting the account deletes its transactions, categories, tags and recurring transactions."}
      </p>
    {/if}
    {#if onDone}
      <Alerts
        form={shown?.errors?.length ? { ...shown, errors: [] } : shown}
        id={messagesId}
        inline
      />
    {/if}
    <FormFooter
      cancelHref={data.from ?? "/"}
      deletion={data.account && !only
        ? {
            formId: `${id}-delete`,
            question: `Delete ${data.account.name} with all of its transactions? This cannot be undone.`,
            pending: removing.pending,
            asked: Boolean(shown && "confirmDelete" in shown)
          }
        : undefined}
      inDialog={Boolean(onDone)}
      label={editing ? "Save" : "Add and switch"}
      {onCancel}
      pending={saving.pending}
      pendingLabel={editing ? "Saving..." : "Adding..."}
    />
  </form>
  {#if data.account && !only}
    <form
      action="{action ?? ''}?/remove"
      hidden
      id="{id}-delete"
      method="post"
      use:enhance={removing.enhance}
    ></form>
  {/if}
</div>
