<script lang="ts">
  import { CircleAlert, CircleCheck } from "@lucide/svelte";

  let { tone, message }: { tone: "success" | "error"; message: string } = $props();
</script>

<p class={["flex items-center justify-center gap-2", tone === "success" ? "notice" : "alert"]}>
  {#if tone === "success"}
    <CircleCheck aria-hidden="true" size={16} />
  {:else}
    <CircleAlert aria-hidden="true" size={16} />
  {/if}
  {message}
</p>
