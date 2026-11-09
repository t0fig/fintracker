<script lang="ts">
  import type { ActionData, PageData } from "./$types";
  import { enhance } from "$app/forms";
  import {
    Autocomplete,
    type AutocompleteOption,
    InputChip,
    RadioGroup,
    RadioItem
  } from "@skeletonlabs/skeleton";

  export let data: PageData;
  export let form: ActionData;
  let category = 1;
  let inputChip: InputChip;
  let inputTag = "";
  let inputTagList: string[];
  let tagOptions: AutocompleteOption<string>[] = (data?.tags || []).map((tag) => ({
    label: tag.name,
    value: tag.name
  }));

  function onTagSelection(event: CustomEvent<AutocompleteOption<string>>): void {
    inputChip.addChip(event.detail.label);
  }
</script>

<div>
  <form action="?/add" class="pl-4 pr-4 pt-4 flex flex-col items-center" method="post" use:enhance>
    <div class="flex items-center">
      <div>
        <label class="label">
          <span>Name</span>
          <br />
          <input
            class="input w-52 {form?.errorFields?.includes('name') ? 'input-error' : ''}"
            name="name"
            placeholder="Name"
            type="text"
            value={form?.data?.name ?? ""}
          />
        </label>
        <label class="label">
          <span>Amount</span>
          <br />
          <input
            class="input w-52 {form?.errorFields?.includes('amount') ? 'input-error' : ''}"
            name="amount"
            placeholder="Amount"
            type="number"
            value={form?.data?.amount ?? ""}
          />
        </label>
        <label class="label">
          <span>Date</span>
          <br />
          <input class="input w-52" name="date" type="date" />
        </label>
      </div>
      <label class="label ml-6" for="category">
        <span>Category</span>
        <br />
        <RadioGroup
          active="variant-filled-primary"
          flexDirection="flex-col"
          hover="hover:variant-soft-primary"
          name="category"
        >
          <RadioItem bind:group={category} name="category" value={0}>Income</RadioItem>
          <RadioItem bind:group={category} name="category" value={1}>Expense</RadioItem>
        </RadioGroup>
      </label>
    </div>

    <div class="flex items-center justify-center mt-6 flex-wrap">
      <label class="label" for="tags">
        <span>Tags</span>
        <br />
        <InputChip
          bind:input={inputTag}
          bind:this={inputChip}
          bind:value={inputTagList}
          name="tags"
        />
        <div class="card w-full max-w-sm max-h-24 p-4 overflow-y-auto" tabindex="-1">
          <Autocomplete
            bind:input={inputTag}
            denylist={inputTagList}
            on:selection={onTagSelection}
            options={tagOptions}
          />
        </div>
      </label>
      <label class="label ml-6">
        <span>Description</span>
        <br />
        <textarea
          class="textarea w-72 h-36"
          name="description"
          placeholder="Enter some long form content."
          rows="4"
        />
      </label>
    </div>
    <button class="btn-xl rounded-2xl variant-filled-primary mt-5 mb-3" type="submit">Add</button>
  </form>
  <form action="?/go_back" class="flex justify-center" method="post" use:enhance>
    <button class="btn rounded-2xl variant-filled-primary mb-3" type="submit">Go back</button>
  </form>
  {#each form?.errors || [] as error}
    <div class="bg-error-50-900-token rounded-2xl p-3 mr-2 text-center mb-1">
      {error.message}
    </div>
  {/each}
  {#if form?.errorMsg}
    <div class="bg-error-50-900-token rounded-2xl mr-2 p-3 text-center mb-1">
      {form.errorMsg}
    </div>
  {/if}
  {#if data?.errorMsg}
    <div class="bg-error-50-900-token rounded-2xl p-3 text-center">
      {data.errorMsg}
    </div>
  {/if}
</div>
