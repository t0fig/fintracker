<script lang="ts">
  import { MESSAGES_ID } from "#lib/utils/forms.svelte.ts";

  type Messages =
    { errors?: { message: string }[]; errorMsg?: string; successMsg?: string } | null | undefined;

  let { form }: { form?: Messages } = $props();
</script>

<div aria-live="polite" class="flex flex-col gap-1 outline-none" id={MESSAGES_ID} tabindex="-1">
  {#each form?.errors ?? [] as error, i (i)}
    <p class="alert">{error.message}</p>
  {/each}
  {#if form?.errorMsg}
    <p class="alert">{form.errorMsg}</p>
  {/if}
  {#if form?.successMsg}
    <p class="notice">{form.successMsg}</p>
  {/if}
</div>
