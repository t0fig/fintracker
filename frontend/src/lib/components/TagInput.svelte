<script lang="ts">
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
  <div class="input flex min-h-10 w-72 flex-wrap items-center gap-1 border px-2 py-1">
    {#each value as tag (tag)}
      <span class="badge inline-flex items-center gap-1">
        {tag}
        <button
          aria-label="Remove tag {tag}"
          class="leading-none"
          onclick={() => (value = value.filter((t) => t !== tag))}
          type="button"
        >
          ×
        </button>
        <input {name} type="hidden" value={tag} />
      </span>
    {/each}
    <input
      bind:value={draft}
      class="min-w-24 flex-1 border-0 bg-transparent p-1 placeholder:text-slate-500 focus:ring-0 dark:placeholder:text-slate-400"
      {id}
      list="{id}-suggestions"
      onblur={commit}
      onkeydown={onKeydown}
      placeholder={value.length ? "" : "Type and press Enter"}
      type="text"
    />
  </div>
  <datalist id="{id}-suggestions">
    {#each remaining as tag (tag)}
      <option value={tag}></option>
    {/each}
  </datalist>
</div>
