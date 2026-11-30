<script module lang="ts">
  import type { Category, Payee, Repetition, Tag } from "#lib/api.ts";
  import type { RepetitionDraft } from "#lib/utils/builders.ts";

  export type RecurringFormData = {
    tags: Tag[];
    categories: Category[];
    payees: Payee[];
    repetition?: Repetition;
    initial?: RepetitionDraft;
  };
</script>

<script lang="ts">
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import Alerts from "#lib/components/Alerts.svelte";
  import FormFooter from "#lib/components/FormFooter.svelte";
  import RepetitionFields from "#lib/components/RepetitionFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import { repetitionFromValues } from "#lib/utils/builders.ts";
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
    data: RecurringFormData;
    form?: Result;
    action?: string;
    onDone?: (location: string) => void;
    onCancel?: () => void;
  } = $props();

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  const messagesId = onDone ? "dialog-messages" : MESSAGES_ID;
  const editing = $derived(Boolean(data.repetition));
  const result = dialogForm<Result>(() => onDone);
  const shown = $derived(result.failure ?? form);
  const saving = createForm({ messagesId, onResult: result.onResult });
  const removing = createForm({ messagesId, onResult: result.onResult });
  const target = $derived(
    action ? `${action}${editing ? "?/save" : ""}` : editing ? "?/save" : undefined
  );
</script>

<div class="flex flex-col gap-4">
  <Alerts form={shown?.errors?.length ? { ...shown, errors: [] } : shown} id={messagesId} />
  {#if shown?.errors?.length}
    <p class="alert" role="alert">Check the highlighted fields.</p>
  {/if}
  <form action={target} class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
    <RepetitionFields
      categories={data.categories}
      errors={shown?.errors}
      initial={shown?.data ? repetitionFromValues(shown.data) : (data.repetition ?? data.initial)}
      payees={data.payees}
      tagSuggestions={data.tags.map((tag) => tag.name)}
    />
    <FormFooter
      cancelHref={resolve("/recurring")}
      inDialog={Boolean(onDone)}
      label={editing ? "Save" : "Add"}
      {onCancel}
      pending={saving.pending}
      pendingLabel={editing ? "Saving..." : "Adding..."}
    >
      {#snippet start()}
        {#if data.repetition}
          <Button disabled={removing.pending} form="{id}-delete" variant="danger">Delete</Button>
        {/if}
      {/snippet}
    </FormFooter>
  </form>
  {#if data.repetition}
    <form
      action="{action ?? ''}?/remove"
      data-confirm="Delete the recurring transaction {data.repetition.transaction
        .payee}? Transactions it already added stay."
      hidden
      id="{id}-delete"
      method="post"
      use:enhance={removing.enhance}
    ></form>
  {/if}
</div>
