<script lang="ts">
  import type { Snippet } from "svelte";
  import Button from "#lib/ui/Button.svelte";

  let {
    inDialog,
    cancelHref,
    onCancel,
    pending,
    label,
    pendingLabel,
    start
  }: {
    inDialog: boolean;
    cancelHref: string;
    onCancel?: () => void;
    pending: boolean;
    label: string;
    pendingLabel: string;
    start?: Snippet;
  } = $props();
</script>

<div
  class={[
    "sticky z-10 flex items-center gap-3 border-t border-line bg-surface py-3",
    inDialog ? "-bottom-5 -mx-5 px-5" : "bottom-16 -mx-4 -mb-4 rounded-b-card px-4 lg:bottom-0"
  ]}
>
  {@render start?.()}
  <span class="flex-1"></span>
  {#if onCancel}
    <Button onclick={onCancel} type="button">Cancel</Button>
  {:else}
    <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- resolved by the caller -->
    <Button href={cancelHref}>Cancel</Button>
  {/if}
  <Button aria-busy={pending} class="min-w-20" disabled={pending} variant="primary">
    {pending ? pendingLabel : label}
  </Button>
</div>
