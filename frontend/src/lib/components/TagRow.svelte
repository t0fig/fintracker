<script lang="ts">
  import { tick } from "svelte";
  import { enhance } from "$app/forms";
  import { Pencil } from "@lucide/svelte";
  import type { Tag } from "#lib/api.ts";
  import ConfirmDelete from "#lib/components/ConfirmDelete.svelte";
  import { MAX_TEXT } from "#lib/api.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";

  let {
    tag,
    renamingAsked = false,
    mergeName,
    deleteAsked = false,
    error
  }: {
    tag: Tag;
    renamingAsked?: boolean;
    mergeName?: string;
    deleteAsked?: boolean;
    error?: string;
  } = $props();

  const id = $props.id();
  // svelte-ignore state_referenced_locally
  let renaming = $state(renamingAsked || Boolean(mergeName));
  // svelte-ignore state_referenced_locally
  let shownName = tag.name;
  $effect(() => {
    if (tag.name !== shownName) {
      shownName = tag.name;
      renaming = false;
    }
  });
  let input: HTMLInputElement | undefined = $state();
  const saving = createForm({ focusMessages: false });
  const uses = $derived(
    tag.transaction_count === 1 ? "1 transaction" : `${tag.transaction_count ?? 0} transactions`
  );

  const startRename = async (event: MouseEvent) => {
    event.preventDefault();
    renaming = true;
    await tick();
    input?.select();
  };
</script>

<li class="relative flex min-h-12 flex-wrap items-center gap-2 px-4 py-1.5">
  {#if mergeName}
    <form action="?/renameTag" class="w-full" method="post" use:enhance={saving.enhance}>
      <input name="id" type="hidden" value={tag.id} />
      <input name="name" type="hidden" value={mergeName} />
      <input name="merge" type="hidden" value="1" />
      <div
        aria-describedby="{id}-merge"
        class="flex flex-wrap items-center gap-2"
        role="alertdialog"
      >
        <p class="min-w-0 flex-1 text-sm" id="{id}-merge">
          A tag named <strong>{mergeName}</strong> exists. Move the {uses} of
          <strong>{tag.name}</strong> to it?
        </p>
        <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- the current page -->
        <a class="btn btn-secondary btn-sm" href="?">Cancel</a>
        <button class="btn btn-primary btn-sm" disabled={saving.pending}>
          Merge into {mergeName}
        </button>
      </div>
    </form>
  {:else if renaming}
    <form
      action="?/renameTag"
      class="flex w-full flex-wrap items-center gap-2"
      method="post"
      use:enhance={saving.enhance}
    >
      <input name="id" type="hidden" value={tag.id} />
      <label class="min-w-0 flex-1">
        <span class="sr-only">New name for {tag.name}</span>
        <input
          aria-describedby={error ? `${id}-error` : undefined}
          aria-invalid={Boolean(error)}
          bind:this={input}
          class="input w-full py-1"
          maxlength={MAX_TEXT}
          name="name"
          required
          type="text"
          value={tag.name}
        />
      </label>
      <button class="btn btn-secondary btn-sm" onclick={() => (renaming = false)} type="button">
        Cancel
      </button>
      <button class="btn btn-primary btn-sm" disabled={saving.pending}>Save</button>
      {#if error}<p class="w-full text-sm text-danger" id="{id}-error">{error}</p>{/if}
    </form>
  {:else}
    <span class="min-w-0 flex-1 truncate font-medium">#{tag.name}</span>
    <span class="text-sm text-muted">{uses}</span>
    <!-- eslint-disable svelte/no-navigation-without-resolve -- the current page -->
    <a
      aria-label="Rename {tag.name}"
      class="btn btn-ghost btn-icon btn-sm"
      href="?rename={tag.id}#tags"
      onclick={startRename}
      title="Rename {tag.name}"
    >
      <Pencil aria-hidden="true" size={16} />
    </a>
    <!-- eslint-enable svelte/no-navigation-without-resolve -->
    <ConfirmDelete
      action="?/removeTag"
      asked={deleteAsked}
      fields={{ id: tag.id }}
      label="Delete {tag.name}"
      question={tag.transaction_count ? `Remove ${tag.name} from ${uses}?` : `Delete ${tag.name}?`}
    />
  {/if}
</li>
