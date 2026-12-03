<script lang="ts">
  import { enhance, type SubmitFunction } from "$app/forms";
  import FileInput from "#lib/components/FileInput.svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let { encrypted = $bindable(false) }: { encrypted?: boolean } = $props();

  const importing = createForm();
  let sizeError: string | undefined = $state();

  const guarded: SubmitFunction = (input) => {
    if (sizeError) {
      input.cancel();
      document.getElementById("fintracker-file")?.focus();
      return;
    }
    return importing.enhance(input);
  };
</script>

<Card aria-labelledby="fintracker-heading">
  <h2 id="fintracker-heading">Restore a Fintracker export</h2>
  <p class="mt-1 text-muted">
    A CSV exported from Fintracker, old or new format. Unknown category names become new categories.
  </p>
  <form
    action="?/fintracker"
    class="mt-4 flex flex-col gap-4"
    enctype="multipart/form-data"
    method="post"
    use:enhance={guarded}
  >
    <label>
      <span class="field-label">CSV file, at most 1 MB</span>
      <FileInput accept=".csv,text/csv" bind:error={sizeError} id="fintracker-file" />
    </label>
    <Toggle bind:checked={encrypted} label="File is encrypted" name="encrypted" />
    {#if encrypted}
      <label>
        <span class="field-label">Import password</span>
        <input autocomplete="off" class="input w-64" name="password" required type="password" />
      </label>
    {/if}
    <div>
      <Button aria-busy={importing.pending} disabled={importing.pending}>
        {importing.pending ? "Restoring..." : "Restore"}
      </Button>
    </div>
  </form>
</Card>
