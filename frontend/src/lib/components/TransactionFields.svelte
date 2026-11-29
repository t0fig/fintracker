<script lang="ts">
  import { MAX_TEXT, type Category } from "#lib/api.ts";
  import type { TransactionDraft } from "#lib/utils/builders.ts";
  import { fitsType, groupCategories } from "#lib/utils/categories.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { TYPE_LABELS } from "#lib/utils/labels.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import TagInput from "#lib/components/TagInput.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";

  let {
    initial = {},
    errors = [],
    tagSuggestions = [],
    categories = [],
    withDate = true
  }: {
    initial?: TransactionDraft;
    errors?: { field: string; message: string }[];
    tagSuggestions?: string[];
    categories?: Category[];
    withDate?: boolean;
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

  const groups = $derived(groupCategories(categories, type));
  const selected = $derived(categories.find((category) => String(category.id) === categoryId));

  $effect(() => {
    if (selected && !fitsType(selected, type)) categoryId = "";
  });
</script>

<div class="flex flex-wrap items-start justify-center gap-6">
  <div class="flex flex-col gap-3">
    <label>
      <span class="field-label">Payee</span>
      <input
        aria-describedby={error("payee") ? `${id}-payee` : undefined}
        aria-invalid={Boolean(error("payee"))}
        class="input w-56"
        maxlength={MAX_TEXT}
        name="payee"
        required
        type="text"
        value={initial.payee ?? ""}
      />
      <FieldMessage id="{id}-payee" message={error("payee")} />
    </label>
    <label>
      <span class="field-label">Amount</span>
      <input
        aria-describedby={error("amount") ? `${id}-amount` : undefined}
        aria-invalid={Boolean(error("amount"))}
        class="input w-56"
        min="0.01"
        name="amount"
        required
        step="0.01"
        type="number"
        value={initial.amount ?? ""}
      />
      <FieldMessage id="{id}-amount" message={error("amount")} />
    </label>
    {#if withDate}
      <label>
        <span class="field-label">Date</span>
        <input
          aria-describedby={error("date") ? `${id}-date` : undefined}
          aria-invalid={Boolean(error("date"))}
          class="input w-56"
          name="date"
          required
          type="date"
          value={initial.date ?? ""}
        />
        <FieldMessage id="{id}-date" message={error("date")} />
      </label>
    {/if}
  </div>
  <div class="flex flex-col gap-3">
    <RadioGroup
      bind:value={type}
      legend="Type"
      name="type"
      options={[
        { value: "income", label: TYPE_LABELS.income },
        { value: "expense", label: TYPE_LABELS.expense }
      ]}
    />
    <label>
      <span class="field-label">Category</span>
      <span class="flex items-center gap-2">
        <CategoryIcon category={selected} size="sm" />
        <select
          aria-describedby={error("category_id") ? `${id}-category` : undefined}
          aria-invalid={Boolean(error("category_id"))}
          bind:value={categoryId}
          class="input w-48"
          name="category_id"
        >
          <option value="">Uncategorised</option>
          {#each groups as group (group.name)}
            <optgroup label={group.name}>
              {#each group.categories as category (category.id)}
                <option value={String(category.id)}>{category.icon} {category.name}</option>
              {/each}
            </optgroup>
          {/each}
        </select>
      </span>
      <FieldMessage id="{id}-category" message={error("category_id")} />
    </label>
  </div>
  <div>
    <TagInput bind:value={tags} label="Tags" name="tags" suggestions={tagSuggestions} />
    <FieldMessage id="{id}-tags" message={error("tags")} />
  </div>
  <label>
    <span class="field-label">Memo</span>
    <textarea
      aria-describedby={error("memo") ? `${id}-memo` : undefined}
      aria-invalid={Boolean(error("memo"))}
      class="input h-32 w-72"
      maxlength={MAX_TEXT}
      name="memo"
      rows="4">{initial.memo ?? ""}</textarea
    >
    <FieldMessage id="{id}-memo" message={error("memo")} />
  </label>
</div>
