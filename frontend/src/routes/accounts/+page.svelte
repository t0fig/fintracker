<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "$lib/components/Alerts.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const accounts = $derived(data.accounts ?? []);
  const currentId = $derived(data.current?.id ?? 0);
</script>

<div class="mx-auto flex max-w-md flex-col gap-6 p-6">
  <section aria-labelledby="accounts-heading" class="panel">
    <h1 class="mb-3 text-lg font-bold" id="accounts-heading">Accounts</h1>
    <ul class="flex flex-col gap-1">
      {#each accounts as account (account.id)}
        <li class="flex items-center gap-2">
          <form action="?/switch" class="flex-1" method="post" use:enhance>
            <input name="id" type="hidden" value={account.id} />
            <button
              aria-current={account.id === currentId ? "true" : undefined}
              class="w-full rounded-xl px-3 py-2 text-left font-semibold hover:bg-primary-100 aria-[current=true]:bg-primary-500 aria-[current=true]:text-slate-900 dark:hover:bg-slate-700"
              type="submit"
            >
              {account.name}
            </button>
          </form>
          {#if account.id !== currentId}
            <form action="?/remove" method="post" use:enhance>
              <input name="id" type="hidden" value={account.id} />
              <button aria-label="Delete account {account.name}" class="btn btn-ghost btn-sm">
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
        <dd>{data.income?.toFixed(2)}</dd>
      </div>
      <div>
        <dt class="font-semibold">Expense</dt>
        <dd>{data.expense?.toFixed(2)}</dd>
      </div>
      <div>
        <dt class="font-semibold">Balance</dt>
        <dd>{data.balance?.toFixed(2)}</dd>
      </div>
    </dl>
  </section>

  <form class="flex flex-col items-center gap-3" method="post" use:enhance>
    <input name="id" type="hidden" value={currentId} />
    <label class="w-64">
      <span class="field-label">Account name</span>
      <input
        class="input w-full {form?.errorFields?.includes('name') ? 'input-error' : ''}"
        name="name"
        type="text"
        value={form?.data?.name ?? ""}
      />
    </label>
    <div class="flex gap-3">
      <button class="btn btn-primary" formaction="?/add" type="submit">Add</button>
      <button class="btn btn-primary" formaction="?/rename" type="submit">Rename current</button>
    </div>
  </form>

  <Alerts {data} {form} />
</div>
