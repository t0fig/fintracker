<script lang="ts">
  import { CircleDashed } from "@lucide/svelte";
  import type { Category } from "#lib/api.ts";
  import { categoryGlyph } from "#lib/utils/categoryGlyphs.ts";

  let {
    category,
    size = "md"
  }: { category?: Pick<Category, "name" | "icon" | "color"> | null; size?: "sm" | "md" } = $props();

  const glyph = $derived(category ? categoryGlyph(category.icon) : undefined);
  const px = $derived(size === "sm" ? 15 : 18);
</script>

<span
  aria-label={category?.name ?? "Uncategorized"}
  class={["category-icon", size === "sm" && "category-icon-sm"]}
  data-color={category?.color ?? "slate"}
  role="img"
>
  {#if glyph}
    {@const Glyph = glyph}
    <Glyph aria-hidden="true" size={px} stroke-width={2} />
  {:else if category}
    {category.icon}
  {:else}
    <CircleDashed aria-hidden="true" class="text-muted" size={px} />
  {/if}
</span>
