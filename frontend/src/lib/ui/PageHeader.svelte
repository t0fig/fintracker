<script lang="ts">
  import type { Snippet } from "svelte";

  let { title, description, actions }: { title: string; description?: string; actions?: Snippet } =
    $props();
</script>

<header class="flex flex-wrap items-center justify-between gap-3">
  <div>
    <h1>{title}</h1>
    {#if description}
      <p class="mt-1 text-muted">{description}</p>
    {/if}
  </div>
  {#if actions}
    <div class="flex flex-wrap items-center gap-2">{@render actions()}</div>
  {/if}
</header>
