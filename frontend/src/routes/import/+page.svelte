<script lang="ts">
  import type { ActionData } from "./$types";
  import { enhance } from "$app/forms";
  import { resolve } from "$app/paths";
  import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
  import Alerts from "#lib/components/Alerts.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import PageHeader from "#lib/ui/PageHeader.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { form }: { form: ActionData } = $props();

  let encrypted = $state(false);
  const importing = createForm();
</script>

<svelte:head>
  <title>Import · Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:px-6">
  <PageHeader
    description="Adds the rows of a Fintracker CSV export, old or new format. Unknown category names become new categories."
    title="Import"
  />
  <Alerts {form} />
  <Card>
    <form
      class="flex flex-col gap-4"
      enctype="multipart/form-data"
      method="post"
      use:enhance={importing.enhance}
    >
      <label>
        <span class="field-label">CSV file, at most 1 MB</span>
        <input
          accept=".csv,text/csv"
          class="input w-full"
          name="file"
          onchange={(event) => {
            const input = event.currentTarget;
            const tooLarge = (input.files?.[0]?.size ?? 0) > MAX_UPLOAD_BYTES;
            input.setCustomValidity(tooLarge ? "The file is larger than 1 MB." : "");
          }}
          required
          type="file"
        />
      </label>
      <Toggle bind:checked={encrypted} label="File is encrypted" name="encrypted" />
      {#if encrypted}
        <label>
          <span class="field-label">Import password</span>
          <input autocomplete="off" class="input w-64" name="password" required type="password" />
        </label>
      {/if}
      <div class="flex gap-3">
        <Button aria-busy={importing.pending} disabled={importing.pending} variant="primary">
          {importing.pending ? "Importing..." : "Import CSV data"}
        </Button>
        <Button href={resolve("/transactions")}>Go to transactions</Button>
      </div>
    </form>
  </Card>
</div>
