<script lang="ts">
  import { goto } from "$app/navigation";
  import { page } from "$app/state";
  import AccountForm, { type AccountFormData } from "#lib/components/AccountForm.svelte";
  import CategoryForm, { type CategoryFormData } from "#lib/components/CategoryForm.svelte";
  import RecurringForm, { type RecurringFormData } from "#lib/components/RecurringForm.svelte";
  import TransactionForm, {
    type TransactionFormData
  } from "#lib/components/TransactionForm.svelte";
  import Dialog from "#lib/ui/Dialog.svelte";
  import type { DialogKind } from "#lib/utils/dialog.ts";

  let pending:
    | { kind: DialogKind; saved: string | null; similar: string | null; undo: string | null }
    | undefined;

  const dialog = $derived(page.state.dialog);
  const action = $derived(dialog ? new URL(dialog.href, page.url.origin).pathname : "");
  const editing = $derived(Boolean(dialog && !/\/(add|new)$/.test(action)));

  const TITLES: Record<DialogKind, [string, string]> = {
    transaction: ["Add a transaction", "Edit transaction"],
    recurring: ["Add a recurring transaction", "Edit recurring transaction"],
    category: ["Add category", "Edit category"],
    account: ["Add account", "Account settings"]
  };

  const close = () => history.go(-(page.state.dialog?.depth ?? 1));

  const done = (location: string) => {
    if (!dialog) return;
    const params = new URL(location, page.url.origin).searchParams;
    pending = {
      kind: dialog.kind,
      saved: params.get("saved"),
      similar: params.get("similar"),
      undo: params.get("undo")
    };
    close();
  };

  $effect(() => {
    if (page.state.dialog || !pending) return;
    const { kind, saved, similar, undo } = pending;
    pending = undefined;
    const url = new URL(page.url.href);
    const key =
      saved && kind !== "transaction" && !saved.includes("-") ? `${kind}-${saved}` : saved;
    for (const [name, value] of [
      ["saved", key],
      ["similar", similar],
      ["undo", undo]
    ] as const) {
      if (value) url.searchParams.set(name, value);
      else url.searchParams.delete(name);
    }
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL
    goto(url, { refreshAll: true, reset: false, replace: true });
  });
</script>

{#if dialog}
  <Dialog onclose={close} title={TITLES[dialog.kind][editing ? 1 : 0]}>
    {#key dialog.href}
      {#if dialog.kind === "transaction"}
        <TransactionForm
          {action}
          data={dialog.data as TransactionFormData}
          onCancel={close}
          onDone={done}
        />
      {:else if dialog.kind === "recurring"}
        <RecurringForm
          {action}
          data={dialog.data as RecurringFormData}
          onCancel={close}
          onDone={done}
        />
      {:else if dialog.kind === "category"}
        <CategoryForm
          {action}
          data={dialog.data as CategoryFormData}
          onCancel={close}
          onDone={done}
        />
      {:else}
        <AccountForm
          {action}
          data={dialog.data as AccountFormData}
          onCancel={close}
          onDone={done}
        />
      {/if}
    {/key}
  </Dialog>
{/if}
