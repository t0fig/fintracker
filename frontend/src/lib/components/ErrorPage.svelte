<script lang="ts">
  import { page } from "$app/state";
</script>

<div class="flex flex-col items-center justify-center gap-4 p-8 text-center">
  <h1 class="text-2xl font-bold">
    Oops! This was not supposed to happen. Please refresh the page or try again later.
  </h1>
  {#if page.error}
    <p class="text-red-600 dark:text-red-400">{page.error.message}</p>
  {/if}
</div>
