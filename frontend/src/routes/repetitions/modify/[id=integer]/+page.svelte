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

  let transactionCategory = data?.repetition?.transaction?.category || "1";
  let frequencyType = data?.repetition?.frequency?.type || "daily";
  let endingType = data?.repetition?.ending_condition?.ending_type || "never";
  let inputChip: InputChip;
  let inputTag = "";
  let inputTagList: string[] = data?.repetition?.transaction?.tags || [];
  let tagOptions: AutocompleteOption<string>[] =
    data?.tags?.map((tag) => ({
      label: tag.name,
      value: tag.name
    })) || [];

  function onTagSelection(event: CustomEvent<AutocompleteOption<string>>): void {
    inputChip.addChip(event.detail.label);
  }
</script>

<div>
  <form action="?/modify" method="post" use:enhance>
    <div class="flex justify-center items-center flex-wrap p-3">
      <div class="flex flex-col mr-12">
        <label class="label mb-12">
          <span>Frequency</span>
          <br />
          <div
            class="m-3 p-4 rounded-2xl flex items-center justify-center bg-surface-100-800-token w-96"
          >
            <div class="flex justify-center items-center">
              <span class="text-xl mr-3">Every</span>
              <input
                class="input w-36 mr-3 {form?.errorFields?.includes('frequencyValue')
                  ? 'input-error'
                  : ''}"
                name="frequencyValue"
                type="number"
                value={data?.repetition?.frequency?.value || ""}
              />
              <select bind:value={frequencyType} class="select" name="frequencyType">
                <option value="daily">days</option>
                <option value="weekly">weeks</option>
                <option value="monthly">months</option>
                <option value="yearly">years</option>
              </select>
            </div>
          </div>
        </label>
        <label class="label">
          <span>Ending condition</span>
          <br />
          <div
            class="m-3 p-4 rounded-2xl flex flex-col items-center bg-surface-100-800-token w-96 h-72"
          >
            <label class="label mb-2" for="endingType">
              <span>Type</span>
              <br />
              <RadioGroup
                active="variant-filled-primary"
                flexDirection="flex-col"
                hover="hover:variant-soft-primary"
                name="endingType"
              >
                <RadioItem bind:group={endingType} name="endingType" value="never">Never</RadioItem>
                <RadioItem bind:group={endingType} name="endingType" value="count"
                  >After given number of repetitions
                </RadioItem>
                <RadioItem bind:group={endingType} name="endingType" value="date"
                  >Before given date
                </RadioItem>
              </RadioGroup>
            </label>
            {#if endingType === "count"}
              <label class="label">
                <span>Count</span>
                <br />
                <input
                  class="input w-52 {form?.errorFields?.includes('endingCount')
                    ? 'input-error'
                    : ''}"
                  type="number"
                  name="endingCount"
                  value={data?.repetition?.ending_condition?.count || ""}
                />
              </label>
            {/if}
            {#if endingType === "date"}
              <label class="label">
                <span>Date</span>
                <br />
                <input
                  class="input w-52"
                  type="date"
                  name="endingDate"
                  value={data?.repetition?.ending_condition?.ending_date
                    ?.split(".")
                    .reverse()
                    .join("-") || ""}
                />
              </label>
            {/if}
          </div>
        </label>
      </div>
      <div class="flex-col">
        <label class="label mb-3 flex justify-center lg:justify-start">
          <div>
            <span>Starting date</span>
            <br />
            <div class="p-3 rounded-2xl bg-surface-100-800-token w-64 flex justify-center">
              <input
                class="input w-52 {form?.errorFields?.includes('startDate') ? 'input-error' : ''}"
                name="startDate"
                type="date"
                value={data?.repetition?.start_date?.split(".").reverse().join("-") || ""}
              />
            </div>
          </div>
        </label>
        <label class="label">
          <span>Template of scheduled transaction</span>
          <br />
          <div class="mr-3 p-4 rounded-2xl flex flex-col items-center bg-surface-100-800-token">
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
                    value={data?.repetition?.transaction?.name || ""}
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
                    value={data?.repetition?.transaction?.amount ?? ""}
                  />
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
                  <RadioItem bind:group={transactionCategory} name="category" value={0}
                    >Income
                  </RadioItem>
                  <RadioItem bind:group={transactionCategory} name="category" value={1}
                    >Expense
                  </RadioItem>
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
                  value={data?.repetition?.transaction?.description || ""}
                />
              </label>
            </div>
          </div>
        </label>
      </div>
    </div>
    <div class="flex justify-center">
      <button class="btn-xl rounded-2xl variant-filled-primary mt-5 mb-3" type="submit"
        >Modify
      </button>
    </div>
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
