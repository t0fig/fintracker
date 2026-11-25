<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import Alerts from "#lib/components/Alerts.svelte";
  import RepetitionFields from "#lib/components/RepetitionFields.svelte";

  let { data, form }: { data: PageData; form: ActionData } = $props();
</script>

<div class="flex flex-col gap-4 p-6">
  <h1 class="text-center text-xl font-bold">Modify scheduled transaction</h1>
  {#if data.repetition}
    <form
      action="?/modify"
      class="panel flex flex-col items-center gap-6"
      method="post"
      use:enhance
    >
      <RepetitionFields
        errorFields={form?.errorFields}
        initial={data.repetition}
        tagSuggestions={(data.tags ?? []).map((tag) => tag.name)}
      />
      <button class="btn btn-primary" type="submit">Modify</button>
    </form>
  {/if}
  <form action="?/go_back" class="flex justify-center" method="post" use:enhance>
    <button class="btn btn-ghost" type="submit">Go back</button>
  </form>
  <Alerts {data} {form} />
</div>
