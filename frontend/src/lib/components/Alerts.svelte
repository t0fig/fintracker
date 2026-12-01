<script lang="ts">
  import { onMount, untrack } from "svelte";
  import { MESSAGES_ID } from "#lib/utils/forms.svelte.ts";
  import { toasts } from "#lib/utils/toasts.svelte.ts";
  import Toast from "#lib/ui/Toast.svelte";

  type Messages =
    { errors?: { message: string }[]; errorMsg?: string; successMsg?: string } | null | undefined;

  let {
    form,
    id = MESSAGES_ID,
    inline = false
  }: { form?: Messages; id?: string; inline?: boolean } = $props();

  let mounted = $state(false);
  onMount(() => (mounted = true));

  $effect(() => {
    const success = form?.successMsg;
    const errors = inline ? [] : [...(form?.errors ?? []).map((e) => e.message), form?.errorMsg];
    if (!mounted) return;
    untrack(() => {
      if (success) toasts.show(success);
      for (const message of errors) toasts.error(message);
    });
  });
</script>

{#if inline || !mounted}
  <div aria-live="polite" class="flex flex-col gap-1 outline-none" {id} tabindex="-1">
    {#each form?.errors ?? [] as error, i (i)}
      <Toast message={error.message} tone="error" />
    {/each}
    {#if form?.errorMsg}
      <Toast message={form.errorMsg} tone="error" />
    {/if}
    {#if form?.successMsg && !mounted}
      <Toast message={form.successMsg} tone="success" />
    {/if}
  </div>
{/if}
