<script lang="ts">
  import type { Snippet } from "svelte";
  import type { ClassValue } from "svelte/elements";

  let {
    label,
    trigger,
    children,
    align = "end",
    class: className
  }: {
    label: string;
    trigger: Snippet;
    children: Snippet;
    align?: "start" | "end";
    class?: ClassValue;
  } = $props();

  const id = $props.id();
</script>

<button
  aria-label={label}
  class={["btn btn-ghost px-2.5 py-1.5", className]}
  popovertarget="{id}-menu"
  style:anchor-name="--{id}"
  title={label}
  type="button"
>
  {@render trigger()}
</button>
<div
  class={["menu", align === "start" ? "menu-start" : "menu-end"]}
  id="{id}-menu"
  popover
  style:position-anchor="--{id}"
>
  {@render children()}
</div>
