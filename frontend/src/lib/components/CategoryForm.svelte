<script module lang="ts">
  import type { Category } from "#lib/api.ts";

  export type CategoryFormData = { groups: string[]; category?: Category };
</script>

<script lang="ts">
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import CategoryFields from "#lib/components/CategoryFields.svelte";
  import FormFooter from "#lib/components/FormFooter.svelte";
  import { createForm, dialogForm, MESSAGES_ID } from "#lib/utils/forms.svelte.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";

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
    data: CategoryFormData;
    form?: Result;
    action?: string;
    onDone?: (location: string) => void;
    onCancel?: () => void;
  } = $props();

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  const messagesId = onDone ? "dialog-messages" : MESSAGES_ID;
  const editing = $derived(Boolean(data.category));
  const result = dialogForm<Result>(() => onDone);
  const shown = $derived(result.failure ?? form);
  const saving = createForm({ messagesId, onResult: result.onResult });
  const removing = createForm({ messagesId, onResult: result.onResult });
  const target = $derived(
    action ? `${action}${editing ? "?/save" : ""}` : editing ? "?/save" : undefined
  );
</script>

<div class="flex flex-col gap-4">
  {#if !onDone}
    <Alerts form={shown?.errors?.length ? { ...shown, errors: [] } : shown} id={messagesId} />
  {/if}
  <form action={target} class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
    <CategoryFields
      errors={shown?.errors}
      groups={data.groups}
      initial={shown?.data ?? data.category ?? {}}
    />
    {#if onDone}
      <Alerts
        form={shown?.errors?.length ? { ...shown, errors: [] } : shown}
        id={messagesId}
        inline
      />
    {/if}
    <FormFooter
      cancelHref="{resolve('/a/[account=integer]/settings', { account: pageAccount() })}#categories"
      deletion={data.category
        ? {
            formId: `${id}-delete`,
            question: `Delete ${data.category.name}? Its transactions become uncategorized.`,
            pending: removing.pending,
            asked: Boolean(shown && "confirmDelete" in shown)
          }
        : undefined}
      inDialog={Boolean(onDone)}
      label={editing ? "Save" : "Add category"}
      {onCancel}
      pending={saving.pending}
      pendingLabel={editing ? "Saving..." : "Adding..."}
    />
  </form>
  {#if data.category}
    <form
      action="{action ?? ''}?/remove"
      hidden
      id="{id}-delete"
      method="post"
      use:enhance={removing.enhance}
    ></form>
  {/if}
</div>
