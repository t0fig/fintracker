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
  import { continuePath } from "#lib/utils/accountPaths.ts";
  import type { DialogKind } from "#lib/utils/dialog.ts";
  import { PROMPT_PARAMS } from "#lib/utils/flash.ts";

  let pending: { kind: DialogKind; location: string } | undefined;

  const dialog = $derived(page.state.dialog);
  const action = $derived(dialog ? new URL(dialog.href, page.url.origin).pathname : "");
  const editing = $derived(Boolean(dialog && !/\/(add|new)$/.test(action)));

  const TITLES: Record<DialogKind, [string, string]> = {
    transaction: ["Add transaction", "Edit transaction"],
    recurring: ["Add recurring transaction", "Edit recurring transaction"],
    category: ["Add category", "Edit category"],
    account: ["Add account", "Edit account"]
  };

  const close = () => history.go(-(page.state.dialog?.depth ?? 1));
  let shell: Dialog | undefined = $state();
  const cancel = () => (shell ? shell.requestClose() : close());

  const done = (location: string) => {
    if (!dialog) return;
    pending = { kind: dialog.kind, location };
    close();
  };

  $effect(() => {
    if (page.state.dialog || !pending) return;
    const { kind, location } = pending;
    pending = undefined;
    const params = new URL(location, page.url.origin).searchParams;
    const path = continuePath(page.url.pathname, location);
    const url = new URL(path === page.url.pathname ? page.url.href : path, page.url.origin);
    const saved = params.get("saved");
    for (const name of PROMPT_PARAMS) {
      const value =
        name === "saved" && saved && kind !== "transaction" && !saved.includes("-")
          ? `${kind}-${saved}`
          : params.get(name);
      if (value) url.searchParams.set(name, value);
      else url.searchParams.delete(name);
    }
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL
    goto(url, { refreshAll: true, reset: false, replace: true });
  });
</script>

{#if dialog}
  {#key dialog.href}
    <Dialog bind:this={shell} onclose={close} title={TITLES[dialog.kind][editing ? 1 : 0]}>
      {#if dialog.kind === "transaction"}
        <TransactionForm
          {action}
          data={dialog.data as TransactionFormData}
          onCancel={cancel}
          onDone={done}
        />
      {:else if dialog.kind === "recurring"}
        <RecurringForm
          {action}
          data={dialog.data as RecurringFormData}
          onCancel={cancel}
          onDone={done}
        />
      {:else if dialog.kind === "category"}
        <CategoryForm
          {action}
          data={dialog.data as CategoryFormData}
          onCancel={cancel}
          onDone={done}
        />
      {:else}
        <AccountForm
          {action}
          data={dialog.data as AccountFormData}
          onCancel={cancel}
          onDone={done}
        />
      {/if}
    </Dialog>
  {/key}
{/if}
