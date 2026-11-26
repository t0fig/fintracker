<script lang="ts">
  let { id, message }: { id: string; message?: string } = $props();
</script>

{#if message}
  <span class="field-error" {id}>{message}</span>
{/if}
