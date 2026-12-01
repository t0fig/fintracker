<script lang="ts">
  import { onMount } from "svelte";
  import { X } from "@lucide/svelte";
  import { addTag } from "#lib/utils/tags.ts";

  let {
    name,
    label,
    suggestions = [],
    value = $bindable([]),
    onlySuggestions = false
  }: {
    name: string;
    label: string;
    suggestions?: string[];
    value?: string[];
    onlySuggestions?: boolean;
  } = $props();

  const id = $props.id();
  let draft = $state("");
  let mounted = $state(false);
  onMount(() => (mounted = true));
  const remaining = $derived(suggestions.filter((tag) => !value.includes(tag)));

  function commit() {
    value = addTag(value, draft, onlySuggestions ? suggestions : undefined);
    draft = "";
  }

  function onKeydown(event: KeyboardEvent) {
    if (event.key === "Enter" || event.key === ",") {
      event.preventDefault();
      commit();
    } else if (event.key === "Backspace" && draft === "" && value.length > 0) {
      value = value.slice(0, -1);
    }
  }
</script>

<div>
  <label class="field-label" for={id}>{label}</label>
  <div class="input flex min-h-10 w-full min-w-64 flex-wrap items-center gap-1 border px-2 py-1">
    {#each value as tag (tag)}
      <span class="chip">
        {tag}
        <button
          aria-label="Remove tag {tag}"
          class="rounded-full text-muted hover:text-fg"
          onclick={() => (value = value.filter((t) => t !== tag))}
          type="button"
        >
          <X aria-hidden="true" size={12} />
        </button>
        <input {name} type="hidden" value={tag} />
      </span>
    {/each}
    <input
      bind:value={draft}
      class="min-w-24 flex-1 border-0 bg-transparent p-1 placeholder:text-muted focus:ring-0"
      {id}
      list="{id}-suggestions"
      name={mounted ? undefined : name}
      onblur={commit}
      onkeydown={onKeydown}
      placeholder={value.length
        ? ""
        : mounted
          ? "Type and press Enter"
          : "Separate tags with commas"}
      type="text"
    />
  </div>
  <datalist id="{id}-suggestions">
    {#each remaining as tag (tag)}
      <option value={tag}></option>
    {/each}
  </datalist>
</div>
