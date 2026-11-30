<script lang="ts">
  import { goto, invalidateAll } from "$app/navigation";
  import { page } from "$app/state";
  import AccountForm, { type AccountFormData } from "#lib/components/AccountForm.svelte";
  import CategoryForm, { type CategoryFormData } from "#lib/components/CategoryForm.svelte";
  import RecurringForm, { type RecurringFormData } from "#lib/components/RecurringForm.svelte";
  import TransactionForm, {
    type TransactionFormData
  } from "#lib/components/TransactionForm.svelte";
  import Dialog from "#lib/ui/Dialog.svelte";
  import Toast from "#lib/ui/Toast.svelte";
  import { SAVED_MESSAGES, type DialogKind } from "#lib/utils/dialog.ts";

  let pending: { kind: DialogKind; saved: string | null; similar: string | null } | undefined;
  let toast: string | undefined = $state();
  let toastTimer: ReturnType<typeof setTimeout> | undefined;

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
    pending = { kind: dialog.kind, saved: params.get("saved"), similar: params.get("similar") };
    close();
  };

  const showToast = (message: string | undefined) => {
    clearTimeout(toastTimer);
    toast = message;
    toastTimer = setTimeout(() => (toast = undefined), 4000);
  };

  $effect(() => {
    if (page.state.dialog || !pending) return;
    const { kind, saved, similar } = pending;
    pending = undefined;
    if (kind === "transaction" && page.url.pathname === "/transactions") {
      const url = new URL(page.url.href);
      for (const [key, value] of [
        ["saved", saved],
        ["similar", similar]
      ] as const) {
        if (value) url.searchParams.set(key, value);
        else url.searchParams.delete(key);
      }
      // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current list URL
      goto(url, { refreshAll: true, reset: false, replace: true });
    } else {
      invalidateAll().then(() => showToast(SAVED_MESSAGES[kind][saved ?? ""]));
    }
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

<div
  class="pointer-events-none fixed inset-x-4 bottom-24 z-30 mx-auto max-w-sm lg:bottom-6"
  role="status"
>
  {#if toast}
    <Toast message={toast} tone="success" />
  {/if}
</div>
