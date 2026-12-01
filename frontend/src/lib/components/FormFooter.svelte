<script lang="ts">
  import { tick, type Snippet } from "svelte";
  import Button from "#lib/ui/Button.svelte";

  type Deletion = { formId: string; question: string; pending: boolean; asked?: boolean };

  let {
    inDialog,
    cancelHref,
    onCancel,
    pending,
    label,
    pendingLabel,
    deletion,
    start
  }: {
    inDialog: boolean;
    cancelHref: string;
    onCancel?: () => void;
    pending: boolean;
    label: string;
    pendingLabel: string;
    deletion?: Deletion;
    start?: Snippet;
  } = $props();

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  let asking = $state(Boolean(deletion?.asked));
  let keep: HTMLButtonElement | undefined = $state();

  const ask = async (event: MouseEvent) => {
    event.preventDefault();
    asking = true;
    await tick();
    keep?.focus();
  };

  const keepIt = async () => {
    asking = false;
    await tick();
    document.querySelector<HTMLElement>(`button[form="${deletion?.formId}"]`)?.focus();
  };
</script>

<div
  class={[
    "sticky z-10 flex min-h-16 items-center gap-3 border-t border-line bg-surface py-3",
    inDialog ? "-bottom-5 -mx-5 px-5" : "bottom-16 -mx-4 -mb-4 rounded-b-card px-4 lg:bottom-0"
  ]}
>
  {#if deletion && asking}
    <div
      aria-describedby="{id}-question"
      aria-modal="false"
      class="flex w-full flex-wrap items-center gap-3"
      onkeydown={(event) => {
        if (event.key !== "Escape") return;
        event.preventDefault();
        event.stopPropagation();
        keepIt();
      }}
      role="alertdialog"
      tabindex="-1"
    >
      <p class="min-w-0 flex-1 text-sm font-medium" id="{id}-question">{deletion.question}</p>
      <button bind:this={keep} class="btn btn-secondary" onclick={keepIt} type="button">
        Keep
      </button>
      <Button
        disabled={deletion.pending}
        form={deletion.formId}
        name="confirmed"
        value="1"
        variant="danger"
      >
        {deletion.pending ? "Deleting..." : "Delete"}
      </Button>
    </div>
  {:else}
    {#if deletion}
      <Button form={deletion.formId} onclick={ask} variant="danger">Delete</Button>
    {/if}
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
  {/if}
</div>
