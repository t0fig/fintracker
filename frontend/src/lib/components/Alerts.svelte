<script lang="ts">
  type Messages = { errors?: { message: string }[]; errorMsg?: string } | null | undefined;

  let { form, data }: { form?: Messages; data?: Messages } = $props();
</script>

<div aria-live="polite" class="mx-auto flex max-w-3xl flex-col gap-1 p-2">
  {#each form?.errors ?? [] as error, i (i)}
    <p class="alert">{error.message}</p>
  {/each}
  {#if form?.errorMsg}
    <p class="alert">{form.errorMsg}</p>
  {/if}
  {#if data?.errorMsg}
    <p class="alert">{data.errorMsg}</p>
  {/if}
</div>
