<script lang="ts">
  import type { Snippet } from "svelte";

  let {
    selected = false,
    children,
    class: className
  }: { selected?: boolean; children: Snippet; class?: string } = $props();
</script>

<span class={["chip", selected && "chip-selected", className]}>{@render children()}</span>
