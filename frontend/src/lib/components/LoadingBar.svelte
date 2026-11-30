<script lang="ts">
  import { navigating } from "$app/state";

  let visible = $state(false);

  $effect(() => {
    if (!navigating.to) {
      visible = false;
      return;
    }
    const timer = setTimeout(() => (visible = true), 200);
    return () => clearTimeout(timer);
  });
</script>

{#if visible}
  <div
    aria-hidden="true"
    class="loading-bar pointer-events-none fixed inset-x-0 top-0 z-40 h-0.5 bg-accent"
  ></div>
{/if}
<span aria-live="polite" class="sr-only">{visible ? "Loading" : ""}</span>
