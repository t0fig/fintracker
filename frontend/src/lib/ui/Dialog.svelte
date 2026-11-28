<script lang="ts">
  import type { Snippet } from "svelte";
  import { X } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";

  let { title, onclose, children }: { title: string; onclose: () => void; children: Snippet } =
    $props();

  const id = $props.id();
  let dialog: HTMLDialogElement | undefined = $state();

  $effect(() => {
    dialog?.showModal();
    return () => dialog?.close();
  });
</script>

<dialog
  aria-labelledby="{id}-title"
  bind:this={dialog}
  class="dialog"
  oncancel={(event) => {
    event.preventDefault();
    onclose();
  }}
  onclick={(event) => event.target === dialog && onclose()}
>
  <div class="flex items-center justify-between gap-3 border-b border-line px-5 py-3">
    <h2 id="{id}-title">{title}</h2>
    <IconButton icon={X} label="Close" onclick={onclose} size="sm" type="button" />
  </div>
  <div class="overflow-y-auto p-5">
    {@render children()}
  </div>
</dialog>
