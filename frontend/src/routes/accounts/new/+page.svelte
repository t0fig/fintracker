<script lang="ts">
  import type { ActionData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import AccountFields from "#lib/components/AccountFields.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { form }: { form: ActionData } = $props();

  const creating = createForm();
  const value = (key: string) => {
    const entry = form?.data?.[key];
    return typeof entry === "string" ? entry : undefined;
  };
</script>

<svelte:head>
  <title>New account · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-2xl flex-col gap-4 px-4 py-6 sm:px-6">
  <PageHeader
    description="A separate ledger with its own categories, tags and recurring transactions. You switch to it once it exists."
    title="New account"
  />
  <Alerts form={form && "errors" in form ? { ...form, errors: [] } : form} />
  <Card>
    <form class="flex flex-col gap-5" method="post" use:enhance={creating.enhance}>
      <AccountFields
        currency={value("currency")}
        errors={form && "errors" in form ? form.errors : []}
        name={value("name")}
      />
      <div class="flex justify-end gap-3">
        <Button href="/">Cancel</Button>
        <Button aria-busy={creating.pending} disabled={creating.pending} variant="primary">
          {creating.pending ? "Creating..." : "Create and switch"}
        </Button>
      </div>
    </form>
  </Card>
</div>
