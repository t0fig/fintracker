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
  import Button from "#lib/ui/Button.svelte";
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
  <Alerts form={shown?.errors?.length ? { ...shown, errors: [] } : shown} id={messagesId} />
  <form action={target} class="flex flex-col gap-5" method="post" use:enhance={saving.enhance}>
    <CategoryFields
      errors={shown?.errors}
      groups={data.groups}
      initial={shown?.data ?? data.category ?? {}}
    />
    <FormFooter
      cancelHref={resolve("/settings/categories")}
      inDialog={Boolean(onDone)}
      label={editing ? "Save" : "Add category"}
      {onCancel}
      pending={saving.pending}
      pendingLabel={editing ? "Saving..." : "Adding..."}
    >
      {#snippet start()}
        {#if data.category}
          <Button disabled={removing.pending} form="{id}-delete" variant="danger">Delete</Button>
        {/if}
      {/snippet}
    </FormFooter>
  </form>
  {#if data.category}
    <form
      action="{action ?? ''}?/remove"
      data-confirm="Delete the category {data.category
        .name}? Its transactions become uncategorized."
      hidden
      id="{id}-delete"
      method="post"
      use:enhance={removing.enhance}
    ></form>
  {/if}
</div>
