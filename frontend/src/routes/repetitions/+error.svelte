<script lang="ts">
  import { page } from "$app/stores";

  let error = $page.error;
</script>

<div class="flex flex-col justify-center items-center font-bold text-3xl">
  <p>Oops! This was not supposed to happen. Please refresh the page or try again later.</p>
  {#if error}
    <p class="text-red-500">{error.message}</p>
  {/if}
</div>
