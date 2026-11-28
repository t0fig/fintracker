<script lang="ts">
  import { MESSAGES_ID } from "#lib/utils/forms.svelte.ts";
  import Toast from "#lib/ui/Toast.svelte";

  type Messages =
    { errors?: { message: string }[]; errorMsg?: string; successMsg?: string } | null | undefined;

  let { form, id = MESSAGES_ID }: { form?: Messages; id?: string } = $props();
</script>

<div aria-live="polite" class="flex flex-col gap-1 outline-none" {id} tabindex="-1">
  {#each form?.errors ?? [] as error, i (i)}
    <Toast message={error.message} tone="error" />
  {/each}
  {#if form?.errorMsg}
    <Toast message={form.errorMsg} tone="error" />
  {/if}
  {#if form?.successMsg}
    <Toast message={form.successMsg} tone="success" />
  {/if}
</div>
