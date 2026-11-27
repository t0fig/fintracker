<script lang="ts">
  import type { Component, Snippet } from "svelte";

  let {
    icon: Icon,
    title,
    description,
    action
  }: {
    icon: Component<{ size?: number; "aria-hidden"?: boolean | "true" }>;
    title: string;
    description?: string;
    action?: Snippet;
  } = $props();
</script>

<div class="flex flex-col items-center gap-2 px-4 py-10 text-center">
  <span class="grid size-12 place-items-center rounded-full bg-accent-soft text-accent-fg">
    <Icon aria-hidden="true" size={22} />
  </span>
  <p class="font-semibold">{title}</p>
  {#if description}
    <p class="max-w-sm text-muted">{description}</p>
  {/if}
  {#if action}
    <div class="mt-2">{@render action()}</div>
  {/if}
</div>
