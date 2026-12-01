<script lang="ts">
  import { tick } from "svelte";
  import { enhance } from "$app/forms";
  import { X } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let {
    action,
    fields,
    label,
    question,
    asked = false
  }: {
    action: string;
    fields: Record<string, string | number>;
    label: string;
    question: string;
    asked?: boolean;
  } = $props();

  const id = $props.id();
  const removing = createForm({ focusMessages: false });
  // svelte-ignore state_referenced_locally
  let asking = $state(asked);
  let keep: HTMLButtonElement | undefined = $state();

  const ask = async (event: MouseEvent) => {
    event.preventDefault();
    asking = true;
    await tick();
    keep?.focus();
  };
</script>

<form {action} class="inline-flex items-center" method="post" use:enhance={removing.enhance}>
  {#each Object.entries(fields) as [name, value] (name)}
    <input {name} type="hidden" {value} />
  {/each}
  {#if asking}
    <span
      aria-describedby="{id}-q"
      class="absolute inset-0 z-10 flex items-center gap-2 bg-surface px-4"
      onkeydown={(event) => {
        if (event.key === "Escape") asking = false;
      }}
      role="alertdialog"
      tabindex="-1"
    >
      <span class="min-w-0 flex-1 truncate text-sm" id="{id}-q" title={question}>{question}</span>
      <button
        bind:this={keep}
        class="btn btn-secondary btn-sm"
        onclick={() => (asking = false)}
        type="button"
      >
        Keep
      </button>
      <button class="btn btn-danger btn-sm" disabled={removing.pending} name="confirmed" value="1">
        Delete
      </button>
    </span>
  {:else}
    <IconButton icon={X} {label} onclick={ask} size="sm" />
  {/if}
</form>
