<script lang="ts">
  import { MAX_TEXT, type CategoryColor, type CategoryRequest } from "#lib/api.ts";
  import { CATEGORY_COLORS } from "#lib/utils/categories.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { KIND_LABELS } from "#lib/utils/labels.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";

  let {
    initial = {},
    errors = [],
    groups = []
  }: {
    initial?: Partial<Record<keyof CategoryRequest, string | number | null>>;
    errors?: { field: string; message: string }[];
    groups?: string[];
  } = $props();

  const id = $props.id();
  const error = (field: string) => fieldError(errors, field);

  // svelte-ignore state_referenced_locally
  let kind = $state(
    initial.kind === "income" || initial.kind === "transfer" ? initial.kind : "expense"
  );
  let color: CategoryColor = $state(
    CATEGORY_COLORS.find((option) => option === initial.color) ?? "slate"
  );
  // svelte-ignore state_referenced_locally
  let icon = $state(String(initial.icon ?? ""));
  // svelte-ignore state_referenced_locally
  let name = $state(String(initial.name ?? ""));
</script>

<div class="flex flex-wrap items-start gap-6">
  <div class="flex flex-col gap-3">
    <div class="flex items-end gap-3">
      <CategoryIcon category={icon ? { name: name || "New category", icon, color } : null} />
      <label>
        <span class="field-label">Icon</span>
        <input
          aria-describedby="{id}-icon-hint{error('icon') ? ` ${id}-icon` : ''}"
          aria-invalid={Boolean(error("icon"))}
          bind:value={icon}
          class="input w-20 text-center"
          maxlength="16"
          name="icon"
          required
          type="text"
        />
      </label>
    </div>
    <span class="text-xs text-muted" id="{id}-icon-hint">One emoji, for example 🛒</span>
    <FieldMessage id="{id}-icon" message={error("icon")} />
    <label>
      <span class="field-label">Name</span>
      <input
        aria-describedby={error("name") ? `${id}-name` : undefined}
        aria-invalid={Boolean(error("name"))}
        bind:value={name}
        class="input w-56"
        maxlength={MAX_TEXT}
        name="name"
        required
        type="text"
      />
      <FieldMessage id="{id}-name" message={error("name")} />
    </label>
    <label>
      <span class="field-label">Group</span>
      <input
        aria-describedby={error("group") ? `${id}-group` : undefined}
        aria-invalid={Boolean(error("group"))}
        class="input w-56"
        list="{id}-groups"
        maxlength={MAX_TEXT}
        name="group"
        required
        type="text"
        value={initial.group ?? ""}
      />
      <datalist id="{id}-groups">
        {#each groups as group (group)}
          <option value={group}></option>
        {/each}
      </datalist>
      <FieldMessage id="{id}-group" message={error("group")} />
    </label>
  </div>
  <div>
    <RadioGroup
      bind:value={kind}
      legend="Kind"
      name="kind"
      options={[
        { value: "expense", label: KIND_LABELS.expense },
        { value: "income", label: KIND_LABELS.income },
        { value: "transfer", label: KIND_LABELS.transfer }
      ]}
    />
    {#if kind === "transfer"}
      <p class="mt-2 max-w-48 text-xs text-muted">
        Money moving between your own accounts. Counts in the balance, not in income or spending.
      </p>
    {/if}
  </div>
  <fieldset class="max-w-72">
    <legend class="field-label">Colour</legend>
    <div class="flex flex-wrap gap-2">
      {#each CATEGORY_COLORS as option (option)}
        <label
          class="cursor-pointer rounded-full p-0.5 ring-accent has-checked:ring-2 has-focus-visible:outline-2 has-focus-visible:outline-accent"
          title={option}
        >
          <input bind:group={color} class="sr-only" name="color" type="radio" value={option} />
          <span class="category-icon category-icon-sm" data-color={option}>
            <span class="size-3 rounded-full" style:background="var(--cat)"></span>
          </span>
          <span class="sr-only">{option}</span>
        </label>
      {/each}
    </div>
    <FieldMessage id="{id}-color" message={error("color")} />
  </fieldset>
</div>
