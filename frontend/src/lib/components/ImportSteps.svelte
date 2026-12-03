<script lang="ts">
  import { IMPORT_STEPS } from "#lib/utils/bankImport.ts";

  let { current }: { current: string } = $props();
</script>

<ol aria-label="Steps" class="flex flex-wrap gap-2 text-sm">
  {#each IMPORT_STEPS as item, index (item.id)}
    <li
      aria-current={item.id === current ? "step" : undefined}
      class="flex items-center gap-2 rounded-full border border-line px-3 py-1 text-muted aria-[current]:border-accent aria-[current]:bg-accent-soft aria-[current]:font-semibold aria-[current]:text-accent-fg"
    >
      <span aria-hidden="true">{index + 1}</span>
      {item.label}
    </li>
  {/each}
</ol>
