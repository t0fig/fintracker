<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { page } from "$app/state";
  import Alerts from "#lib/components/Alerts.svelte";
  import AccountFields from "#lib/components/AccountFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  const saving = createForm();
  const removing = createForm();
  const only = $derived((page.data.accounts?.length ?? 0) <= 1);
  const value = (key: string, fallback: string) => {
    const entry = form?.data?.[key];
    return typeof entry === "string" ? entry : fallback;
  };
  const query = $derived(page.url.search);
</script>

<svelte:head>
  <title>{data.account.name} · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader title="Account settings" />
  <Alerts form={form && "errors" in form ? { ...form, errors: [] } : form} />
  <Card>
    <form
      action="?/save{query ? `&${query.slice(1)}` : ''}"
      class="flex flex-col gap-5"
      method="post"
      use:enhance={saving.enhance}
    >
      <AccountFields
        currency={value("currency", data.account.currency)}
        errors={form && "errors" in form ? form.errors : []}
        name={value("name", data.account.name)}
      />
      <div class="flex justify-end gap-3">
        <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- a checked return path -->
        <Button href={data.from}>Cancel</Button>
        <Button aria-busy={saving.pending} disabled={saving.pending} variant="primary">
          {saving.pending ? "Saving..." : "Save"}
        </Button>
      </div>
    </form>
  </Card>

  <Card aria-labelledby="delete-heading">
    <h2 id="delete-heading">Delete this account</h2>
    {#if only}
      <p class="mt-1 text-muted">It is your only account, so it cannot be deleted.</p>
    {:else}
      <p class="mt-1 text-muted">
        Its transactions, categories, tags and recurring transactions are deleted with it.
      </p>
      <form
        action="?/remove"
        class="mt-3"
        data-confirm="Delete the account {data.account
          .name} with all of its transactions? This cannot be undone."
        method="post"
        use:enhance={removing.enhance}
      >
        <Button disabled={removing.pending} variant="danger">Delete {data.account.name}</Button>
      </form>
    {/if}
  </Card>
</div>
