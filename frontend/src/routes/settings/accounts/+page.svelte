<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { page } from "$app/state";
  import Alerts from "#lib/components/Alerts.svelte";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import { X } from "@lucide/svelte";
  import Amount from "#lib/ui/Amount.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm, fieldError } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const currentId = $derived(page.data.currentAccount?.id ?? 0);
  const currency = $derived(page.data.currentAccount?.currency ?? "USD");
  const switching = createForm();
  const removing = createForm();
  const editing = createForm();
  const nameError = $derived(fieldError(form?.errors, "name"));
  const currencyError = $derived(fieldError(form?.errors, "currency"));
  const CURRENCIES = ["USD", "EUR", "GBP", "CAD", "AUD", "CHF", "JPY", "SEK", "NOK", "DKK"];
</script>

<svelte:head>
  <title>Accounts · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader title="Accounts" />
  <Alerts {form} />

  <Card aria-label="Your accounts">
    <ul class="flex flex-col gap-1">
      {#each data.accounts as account (account.id)}
        <li class="flex items-center gap-2">
          <form action="?/switch" class="flex-1" method="post" use:enhance={switching.enhance}>
            <input name="id" type="hidden" value={account.id} />
            <button
              aria-current={account.id === currentId ? "true" : undefined}
              class="w-full rounded-card px-3 py-2 text-left font-medium hover:bg-subtle aria-[current=true]:bg-accent-soft aria-[current=true]:text-accent-fg"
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
              <IconButton
                disabled={removing.pending}
                icon={X}
                label="Delete account {account.name}"
                size="sm"
              />
            </form>
          {/if}
        </li>
      {/each}
    </ul>
    <dl class="mt-4 flex justify-around gap-2 text-center text-sm">
      <div>
        <dt class="text-xs font-medium text-muted">Income</dt>
        <dd><Amount amount={data.income} {currency} /></dd>
      </div>
      <div>
        <dt class="text-xs font-medium text-muted">Expense</dt>
        <dd><Amount amount={data.expense} {currency} /></dd>
      </div>
      <div>
        <dt class="text-xs font-medium text-muted">Balance</dt>
        <dd><Amount amount={data.balance} {currency} /></dd>
      </div>
    </dl>
  </Card>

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
      <span class="text-xs text-muted" id="account-name-hint"> Saved in capitals. </span>
      <FieldMessage id="account-name-error" message={nameError} />
    </label>
    <label class="w-64">
      <span class="field-label">Currency</span>
      <input
        aria-describedby="account-currency-hint{currencyError ? ' account-currency-error' : ''}"
        aria-invalid={Boolean(currencyError)}
        autocapitalize="characters"
        class="input w-full uppercase"
        list="account-currencies"
        maxlength="3"
        name="currency"
        type="text"
        value={form?.data?.currency ?? currency}
      />
      <datalist id="account-currencies">
        {#each CURRENCIES as code (code)}
          <option value={code}></option>
        {/each}
      </datalist>
      <span class="text-xs text-muted" id="account-currency-hint">
        For display only; amounts are not converted.
      </span>
      <FieldMessage id="account-currency-error" message={currencyError} />
    </label>
    <div class="flex gap-3">
      <Button disabled={editing.pending} formaction="?/add" type="submit" variant="primary">
        Add
      </Button>
      <Button disabled={editing.pending} formaction="?/rename" type="submit">Save current</Button>
    </div>
  </form>
</div>
