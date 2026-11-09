<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import { ListBox, ListBoxItem } from "@skeletonlabs/skeleton";

  export let data: PageData;
  export let form: ActionData;
  $: accounts = data.accounts || [];
  $: selectedAccountId = data?.current?.id || 0;

  function onSubmit({ formData }: { formData: FormData }) {
    formData.set("id", selectedAccountId.toString());
  }
</script>

<div class="flex flex-col justify-center items-center">
  <ListBox class="bg-surface-100-800-token p-6 m-8 w-96 font-bold">
    {#each accounts as { id, name } (id)}
      <form action="?/switch" method="post" use:enhance>
        <input hidden type="number" name="id" bind:value={id} />
        <button class="mb-3 w-full" type="submit">
          <ListBoxItem bind:group={selectedAccountId} name="x" value={id}>
            {name}
            <svelte:fragment slot="trail">
              <form class="w-3" action="?/remove" method="post" use:enhance>
                <input hidden type="number" name="id" bind:value={id} />
                {#if id !== selectedAccountId}
                  <button type="submit">ㄨ</button>
                {/if}
              </form>
            </svelte:fragment>
          </ListBoxItem>
        </button>
      </form>
    {/each}
    <div class="flex justify-around">
      <span class="badge variant-filled-primary">Income: {data?.income}</span>
      <span class="badge variant-filled-primary">Expense: {data?.expense}</span>
      <span class="badge variant-filled-primary">Balance: {data?.balance}</span>
    </div>
  </ListBox>

  <form class="mt-3 mb-3" method="post" use:enhance={onSubmit}>
    <input hidden name="id" type="number" value={selectedAccountId} />
    <div class="flex flex-col items-center">
      <input
        class="input w-64 {form?.errorFields?.includes('name') ? 'input-error' : ''}"
        name="name"
        placeholder="Name"
        type="text"
        value={form?.data?.name ?? ""}
      />
      <div class="flex justify-center">
        <button
          class="btn variant-filled-primary mt-4 ml-2 mr-2 w-20"
          formaction="?/add"
          type="submit"
          >Add
        </button>
        <button
          class="btn variant-filled-primary mt-4 ml-2 mr-2 w-20"
          formaction="?/rename"
          type="submit"
          >Rename
        </button>
      </div>
    </div>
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
    <div class="bg-error-50-900-token rounded-2xl p-3 text-center">
      {data.errorMsg}
    </div>
  {/if}
</div>
