<script lang="ts">
  import { CircleDashed } from "@lucide/svelte";
  import type { Category } from "#lib/api.ts";

  let {
    category,
    size = "md"
  }: { category?: Pick<Category, "name" | "icon" | "color"> | null; size?: "sm" | "md" } = $props();
</script>

<span
  aria-label={category?.name ?? "Uncategorized"}
  class={["category-icon", size === "sm" && "category-icon-sm"]}
  data-color={category?.color ?? "slate"}
  role="img"
>
  {#if category}
    {category.icon}
  {:else}
    <CircleDashed aria-hidden="true" class="text-muted" size={size === "sm" ? 14 : 18} />
  {/if}
</span>
