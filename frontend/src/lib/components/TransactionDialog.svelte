<script lang="ts">
  import { goto, invalidateAll } from "$app/navigation";
  import { page } from "$app/state";
  import TransactionForm from "#lib/components/TransactionForm.svelte";
  import Dialog from "#lib/ui/Dialog.svelte";
  import Toast from "#lib/ui/Toast.svelte";
  import { TRANSACTION_SAVED } from "#lib/utils/dialog.ts";

  let pending: { saved: string | null; similar: string | null } | undefined;
  let toast: string | undefined = $state();
  let toastTimer: ReturnType<typeof setTimeout> | undefined;

  const close = () => history.back();

  const done = (location: string) => {
    const params = new URL(location, page.url.origin).searchParams;
    pending = { saved: params.get("saved"), similar: params.get("similar") };
    close();
  };

  const showToast = (message: string | undefined) => {
    clearTimeout(toastTimer);
    toast = message;
    toastTimer = setTimeout(() => (toast = undefined), 4000);
  };

  $effect(() => {
    if (page.state.dialog || !pending) return;
    const { saved, similar } = pending;
    pending = undefined;
    if (page.url.pathname === "/transactions") {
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
      invalidateAll().then(() => showToast(TRANSACTION_SAVED[saved ?? ""]));
    }
  });
</script>

{#if page.state.dialog}
  <Dialog
    onclose={close}
    title={page.state.dialog.data.transaction ? "Edit transaction" : "New transaction"}
  >
    <TransactionForm
      action={new URL(page.state.dialog.href, page.url.origin).pathname}
      data={page.state.dialog.data}
      onCancel={close}
      onDone={done}
    />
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
