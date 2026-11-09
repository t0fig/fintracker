<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { ListBox, ListBoxItem } from "@skeletonlabs/skeleton";

  export let data: PageData;
  export let form: ActionData;
  $: tags = data.tags || [];
  let selected = 0;
</script>

<div class="flex flex-col justify-center items-center">
  <ListBox
    class="bg-surface-100-800-token p-6 m-8 w-96 text-surface-900-50-token font-bold text-2xl"
    disabled
  >
    {#each tags as { id, name } (id)}
      <ListBoxItem bind:group={selected} name="x" value={id}>
        {name}
        <svelte:fragment slot="trail">
          <form class="w-3" action="?/remove" method="post" use:enhance>
            <input hidden type="number" name="id" bind:value={id} />
            <button type="submit">ㄨ</button>
          </form>
        </svelte:fragment>
      </ListBoxItem>
    {/each}
  </ListBox>
  <form action="?/add" class="flex justify-center mb-3" method="post" use:enhance>
    <input
      class="input w-64 {form?.errorFields?.includes('name') ? 'input-error' : ''}"
      name="name"
      placeholder="Name of new tag"
      type="text"
      value={form?.data?.name ?? ""}
    />
    <button class="btn variant-filled-primary ml-4 w-20" type="submit">Add</button>
  </form>

  {#each form?.errors || [] as error}
    <div class="bg-error-50-900-token rounded-2xl p-3 text-center mb-1">
      {error.message}
    </div>
  {/each}

  {#if form?.errorMsg}
    <div class="bg-error-50-900-token rounded-2xl p-3 text-center mb-1">
      {form.errorMsg}
    </div>
  {/if}
  {#if data?.errorMsg}
    <div class="bg-error-50-900-token rounded-2xl p-3 text-center mb-1">
      {data.errorMsg}
    </div>
  {/if}
</div>
