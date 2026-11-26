<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { page } from "$app/state";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import { createForm, fieldError } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const currentId = $derived(page.data.currentAccount?.id ?? 0);
  const switching = createForm();
  const removing = createForm();
  const editing = createForm();
  const nameError = $derived(fieldError(form?.errors, "name"));
</script>

<svelte:head>
  <title>Accounts · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-md flex-col gap-6 p-6">
  <h1 class="text-xl font-bold">Accounts</h1>
  <Alerts {form} />

  <section aria-label="Your accounts" class="panel">
    <ul class="flex flex-col gap-1">
      {#each data.accounts as account (account.id)}
        <li class="flex items-center gap-2">
          <form action="?/switch" class="flex-1" method="post" use:enhance={switching.enhance}>
            <input name="id" type="hidden" value={account.id} />
            <button
              aria-current={account.id === currentId ? "true" : undefined}
              class="w-full rounded-xl px-3 py-2 text-left font-semibold hover:bg-primary-100 aria-[current=true]:bg-primary-500 aria-[current=true]:text-slate-900 dark:hover:bg-slate-700"
              disabled={switching.pending}
              type="submit"
            >
              {account.name}
            </button>
          </form>
          {#if account.id !== currentId}
            <form
              action="?/remove"
              data-confirm="Delete the account {account.name}? All of its transactions, tags and scheduled transactions are deleted too."
              method="post"
              use:enhance={removing.enhance}
            >
              <input name="id" type="hidden" value={account.id} />
              <button
                aria-label="Delete account {account.name}"
                class="btn btn-ghost btn-sm"
                disabled={removing.pending}
              >
                ×
              </button>
            </form>
          {/if}
        </li>
      {/each}
    </ul>
    <dl class="mt-4 flex justify-around gap-2 text-center text-sm">
      <div>
        <dt class="font-semibold">Income</dt>
        <dd>{data.income.toFixed(2)}</dd>
      </div>
      <div>
        <dt class="font-semibold">Expense</dt>
        <dd>{data.expense.toFixed(2)}</dd>
      </div>
      <div>
        <dt class="font-semibold">Balance</dt>
        <dd>{data.balance.toFixed(2)}</dd>
      </div>
    </dl>
  </section>

  <form class="flex flex-col items-center gap-3" method="post" use:enhance={editing.enhance}>
    <input name="id" type="hidden" value={currentId} />
    <label class="w-64">
      <span class="field-label">Account name</span>
      <input
        aria-describedby="account-name-hint{nameError ? ' account-name-error' : ''}"
        aria-invalid={Boolean(nameError)}
        class="input w-full"
        maxlength={MAX_TEXT}
        name="name"
        required
        type="text"
        value={form?.data?.name ?? ""}
      />
      <span class="text-xs text-slate-500 dark:text-slate-400" id="account-name-hint">
        Saved in capitals.
      </span>
      <FieldMessage id="account-name-error" message={nameError} />
    </label>
    <div class="flex gap-3">
      <button class="btn btn-primary" disabled={editing.pending} formaction="?/add" type="submit">
        Add
      </button>
      <button
        class="btn btn-primary"
        disabled={editing.pending}
        formaction="?/rename"
        type="submit"
      >
        Rename current
      </button>
    </div>
  </form>
</div>
