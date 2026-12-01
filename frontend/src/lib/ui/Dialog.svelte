<script lang="ts">
  import { tick, type Snippet } from "svelte";
  import { X } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";

  let { title, onclose, children }: { title: string; onclose: () => void; children: Snippet } =
    $props();

  const id = $props.id();
  let dialog: HTMLDialogElement | undefined = $state();
  let keep: HTMLButtonElement | undefined = $state();
  let asking = $state(false);
  let initial = "";

  const snapshot = () =>
    [...(dialog?.querySelectorAll("form") ?? [])]
      .map((form) =>
        [...new FormData(form)]
          .map(([name, value]) => `${name}=${typeof value === "string" ? value : value.name}`)
          .join("&")
      )
      .join("|");

  $effect(() => {
    const opener = document.activeElement as HTMLElement | null;
    dialog?.showModal();
    tick().then(() => (initial = snapshot()));
    return () => {
      dialog?.close();
      if (opener?.isConnected) opener.focus();
    };
  });

  export const requestClose = async () => {
    if (asking || snapshot() === initial) {
      onclose();
      return;
    }
    asking = true;
    await tick();
    keep?.focus();
  };

  const keepEditing = () => {
    asking = false;
  };
</script>

<dialog
  aria-labelledby="{id}-title"
  bind:this={dialog}
  class="dialog"
  oncancel={(event) => {
    event.preventDefault();
    if (asking) keepEditing();
    else requestClose();
  }}
  onclick={(event) => event.target === dialog && requestClose()}
>
  <div class="flex items-center justify-between gap-3 border-b border-line px-5 py-3">
    <h2 id="{id}-title">{title}</h2>
    <IconButton icon={X} label="Close" onclick={requestClose} size="sm" type="button" />
  </div>
  <div class="relative flex min-h-0 flex-1 flex-col">
    <div class="min-h-0 flex-1 overflow-y-auto p-5" inert={asking}>
      {@render children()}
    </div>
    {#if asking}
      <div
        aria-describedby="{id}-discard"
        aria-modal="false"
        class="absolute inset-x-0 bottom-0 flex flex-wrap items-center gap-3 border-t border-line bg-surface px-5 py-3 shadow-[0_-8px_16px_-8px_rgb(0_0_0/0.15)]"
        role="alertdialog"
      >
        <p class="min-w-0 flex-1 text-sm font-medium" id="{id}-discard">Discard your changes?</p>
        <button bind:this={keep} class="btn btn-secondary" onclick={keepEditing} type="button">
          Keep editing
        </button>
        <button class="btn btn-danger" onclick={onclose} type="button">Discard</button>
      </div>
    {/if}
  </div>
</dialog>
