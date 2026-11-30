<script lang="ts">
  import { MAX_TEXT, type Category, type Payee } from "#lib/api.ts";
  import type { TransactionDraft } from "#lib/utils/builders.ts";
  import { fitsType, groupCategories, NEW_CATEGORY } from "#lib/utils/categories.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import { findPayee, payeeNames } from "#lib/utils/payees.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";

  let {
    initial = {},
    errors = [],
    tagSuggestions = [],
    categories = [],
    payees = [],
    withDate = true,
    autofocus = false
  }: {
    initial?: TransactionDraft;
    errors?: { field: string; message: string }[];
    tagSuggestions?: string[];
    categories?: Category[];
    payees?: Payee[];
    withDate?: boolean;
    autofocus?: boolean;
  } = $props();

  const id = $props.id();
  const error = (field: string) => fieldError(errors, field);

  // Seeded once from the incoming values; the form owns them after that.
  // svelte-ignore state_referenced_locally
  let type = $state(initial.type ?? "expense");
  // svelte-ignore state_referenced_locally
  let categoryId = $state(initial.category_id ? String(initial.category_id) : "");
  // svelte-ignore state_referenced_locally
  let tags: string[] = $state([...(initial.tags ?? [])]);
  // svelte-ignore state_referenced_locally
  let payee = $state(initial.payee ?? "");
  // svelte-ignore state_referenced_locally
  let amount: number | undefined = $state(initial.amount ?? undefined);
  // svelte-ignore state_referenced_locally
  let date = $state(initial.date ?? "");
  // svelte-ignore state_referenced_locally
  let memo = $state(initial.memo ?? "");
  let categoryFromPayee = $state(false);

  const groups = $derived(groupCategories(categories, type));
  const selected = $derived(categories.find((category) => String(category.id) === categoryId));
  const names = $derived(payeeNames(payees));

  $effect(() => {
    if (selected && !fitsType(selected, type)) categoryId = "";
  });

  const learnFromPayee = () => {
    if (categoryId && !categoryFromPayee) return;
    const known = findPayee(payees, payee);
    if (!known) return;
    type = known.type;
    categoryId = known.category_id === null ? "" : String(known.category_id);
    categoryFromPayee = categoryId !== "";
  };
</script>

<div class="grid grid-cols-1 gap-x-5 gap-y-4 sm:grid-cols-2">
  <label>
    <span class="field-label">Amount</span>
    <!-- svelte-ignore a11y_autofocus -->
    <input
      aria-describedby={error("amount") ? `${id}-amount` : undefined}
      aria-invalid={Boolean(error("amount"))}
      {autofocus}
      bind:value={amount}
      class="input w-full text-lg font-semibold tabular-nums"
      inputmode="decimal"
      min="0.01"
      name="amount"
      placeholder="0.00"
      required
      step="0.01"
      type="number"
    />
    <FieldMessage id="{id}-amount" message={error("amount")} />
  </label>
  <div class="self-end">
    <RadioGroup
      bind:value={type}
      hideLegend
      legend="Type"
      name="type"
      options={[
        { value: "expense", label: TYPE_LABELS.expense },
        { value: "income", label: TYPE_LABELS.income }
      ]}
    />
  </div>
  <label>
    <span class="field-label">Name</span>
    <input
      aria-describedby={error("payee") ? `${id}-payee` : undefined}
      aria-invalid={Boolean(error("payee"))}
      autocomplete="off"
      bind:value={payee}
      class="input w-full"
      list="{id}-payees"
      maxlength={MAX_TEXT}
      name="payee"
      oninput={learnFromPayee}
      placeholder={type === "income" ? "e.g. Employer" : "e.g. Whole Foods"}
      required
      type="text"
    />
    <datalist id="{id}-payees">
      {#each names as name (name)}
        <option value={name}></option>
      {/each}
    </datalist>
    <FieldMessage id="{id}-payee" message={error("payee")} />
  </label>
  <div class="group">
    <label class="field-label" for="{id}-category-select">
      {categoryFromPayee ? "Category, as last time" : "Category"}
    </label>
    <span class="flex items-center gap-2">
      <CategoryIcon category={selected} size="sm" />
      <select
        aria-describedby={error("category_id") ? `${id}-category` : undefined}
        aria-invalid={Boolean(error("category_id"))}
        bind:value={categoryId}
        class="input w-full min-w-0"
        id="{id}-category-select"
        name="category_id"
        onchange={() => (categoryFromPayee = false)}
      >
        <option value="">Uncategorized</option>
        {#each groups as group (group.name)}
          <optgroup label={group.name}>
            {#each group.categories as category (category.id)}
              <option value={String(category.id)}>{category.icon} {category.name}</option>
            {/each}
          </optgroup>
        {/each}
        <option value={NEW_CATEGORY}>+ Add a category...</option>
      </select>
    </span>
    <label class="mt-2 hidden group-has-[option[value=new]:checked]:block">
      <span class="sr-only">Name of the new category</span>
      <input
        class="input w-full"
        maxlength={MAX_TEXT}
        name="new_category"
        placeholder="New category name"
        type="text"
      />
    </label>
    <FieldMessage id="{id}-category" message={error("category_id")} />
  </div>
  {#if withDate}
    <label>
      <span class="field-label">Date</span>
      <input
        aria-describedby={error("date") ? `${id}-date` : undefined}
        aria-invalid={Boolean(error("date"))}
        bind:value={date}
        class="input w-full"
        name="date"
        required
        type="date"
      />
      <FieldMessage id="{id}-date" message={error("date")} />
    </label>
  {/if}
  <div class={[!withDate && "sm:col-span-2"]}>
    <TagInput bind:value={tags} label="Tags" name="tags" suggestions={tagSuggestions} />
    <FieldMessage id="{id}-tags" message={error("tags")} />
  </div>
  <label class="sm:col-span-2">
    <span class="field-label">Note</span>
    <textarea
      aria-describedby={error("memo") ? `${id}-memo` : undefined}
      aria-invalid={Boolean(error("memo"))}
      bind:value={memo}
      class="input w-full"
      maxlength={MAX_TEXT}
      name="memo"
      rows="2"></textarea>
    <FieldMessage id="{id}-memo" message={error("memo")} />
  </label>
</div>
