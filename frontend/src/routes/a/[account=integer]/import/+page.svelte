<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import Alerts from "#lib/components/Alerts.svelte";
  import BankCheckStep from "#lib/components/BankCheckStep.svelte";
  import BankColumnsStep from "#lib/components/BankColumnsStep.svelte";
  import BankFileStep from "#lib/components/BankFileStep.svelte";
  import FintrackerRestore from "#lib/components/FintrackerRestore.svelte";
  import ImportDone from "#lib/components/ImportDone.svelte";
  import ImportSteps from "#lib/components/ImportSteps.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();

  let encrypted = $state(false);
  const bank = $derived(form && "bank" in form ? form.bank : undefined);
  const imported = $derived(form && "imported" in form ? form.imported : undefined);
  const step = $derived(bank?.step ?? "file");
  const account = $derived(String(data.activeAccount.id));
</script>

<svelte:head>
  <title>Import · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-4xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader description="Bring in your bank's statement as a CSV file." title="Import" />

  <ImportSteps current={imported ? "done" : step} />

  <Alerts {form} />
  {#if imported}
    <ImportDone {account} {imported} summary={form && "summary" in form ? form.summary : ""} />
  {:else if step === "file"}
    <BankFileStep />
  {:else if bank?.step === "columns"}
    {#key bank}
      <BankColumnsStep
        {account}
        content={bank.content}
        mapping={bank.mapping ?? {}}
        preview={bank.preview}
      />
    {/key}
  {:else if bank?.step === "check"}
    <BankCheckStep
      categories={data.categories}
      check={bank.check}
      content={bank.content}
      currency={data.activeAccount.currency}
      mapping={bank.mapping}
    />
  {/if}

  {#if step === "file" && !imported}
    <FintrackerRestore bind:encrypted />
  {/if}
</div>
