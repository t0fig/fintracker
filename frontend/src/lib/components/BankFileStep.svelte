<script lang="ts">
  import { enhance, type SubmitFunction } from "$app/forms";
  import FileInput from "#lib/components/FileInput.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  const previewing = createForm();
  let sizeError: string | undefined = $state();

  const guarded: SubmitFunction = (input) => {
    if (sizeError) {
      input.cancel();
      document.getElementById("bank-file")?.focus();
      return;
    }
    return previewing.enhance(input);
  };
</script>

<Card aria-labelledby="bank-heading">
  <h2 id="bank-heading">Bank statement</h2>
  <p class="mt-1 text-muted">
    A CSV of at most 1 MB from your bank's website. You match the columns and check every row before
    anything is added. Rows already in the account are skipped, and names you have categorized
    before keep their category.
  </p>
  <form
    action="?/preview"
    class="mt-4 flex flex-wrap items-end gap-4"
    enctype="multipart/form-data"
    method="post"
    use:enhance={guarded}
  >
    <label class="min-w-64 flex-1">
      <span class="field-label">Statement file</span>
      <FileInput accept=".csv,text/csv,text/plain" bind:error={sizeError} id="bank-file" />
    </label>
    <Button aria-busy={previewing.pending} disabled={previewing.pending} variant="primary">
      {previewing.pending ? "Reading..." : "Next: columns"}
    </Button>
  </form>
</Card>
