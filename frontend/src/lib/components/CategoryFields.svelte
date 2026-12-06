<script lang="ts">
  import { MAX_TEXT, type CategoryColor, type CategoryRequest } from "#lib/api.ts";
  import { CATEGORY_COLORS, CATEGORY_ICONS } from "#lib/utils/categories.ts";
  import { categoryGlyph } from "#lib/utils/categoryGlyphs.ts";
  import { fieldError } from "#lib/utils/forms.svelte.ts";
  import { KIND_LABELS } from "#lib/utils/labels.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import RadioGroup from "#lib/components/RadioGroup.svelte";
  import CategoryIcon from "#lib/ui/CategoryIcon.svelte";
  import Menu from "#lib/ui/Menu.svelte";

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
  // svelte-ignore state_referenced_locally
  let group = $state(String(initial.group ?? ""));
  // svelte-ignore state_referenced_locally
  let limit = $state(String(initial.monthly_limit ?? ""));

  const pick = (event: MouseEvent & { currentTarget: HTMLButtonElement }, emoji: string) => {
    icon = emoji;
    event.currentTarget.closest<HTMLElement>("[popover]")?.hidePopover();
  };
</script>

<div class="grid grid-cols-1 gap-x-5 gap-y-4 sm:grid-cols-2">
  <label class="sm:col-span-2">
    <span class="field-label">Name</span>
    <span class="flex items-center gap-3">
      <CategoryIcon category={icon ? { name: name || "New category", icon, color } : null} />
      <input
        aria-describedby={error("name") ? `${id}-name` : undefined}
        aria-invalid={Boolean(error("name"))}
        bind:value={name}
        class="input w-full"
        maxlength={MAX_TEXT}
        name="name"
        required
        type="text"
      />
    </span>
    <FieldMessage id="{id}-name" message={error("name")} />
  </label>
  <div>
    <label class="field-label" for="{id}-icon">Icon</label>
    <div class="flex items-center gap-2">
      <input
        aria-describedby="{id}-icon-hint{error('icon') ? ` ${id}-icon-error` : ''}"
        aria-invalid={Boolean(error("icon"))}
        bind:value={icon}
        class="input w-20 text-center text-lg"
        id="{id}-icon"
        maxlength="16"
        name="icon"
        placeholder="🏷️"
        type="text"
      />
      <Menu align="start" class="btn-secondary border border-line" label="Choose an icon">
        {#snippet trigger()}Choose{/snippet}
        <div class="grid grid-cols-8 gap-1 p-1">
          {#each CATEGORY_ICONS as emoji (emoji)}
            {@const Glyph = categoryGlyph(emoji)}
            <button
              aria-label="Use {emoji}"
              aria-pressed={icon === emoji}
              class="grid size-9 place-items-center rounded-lg text-lg hover:bg-subtle aria-pressed:bg-accent-soft aria-pressed:text-accent-fg"
              onclick={(event) => pick(event, emoji)}
              type="button"
            >
              {#if Glyph}<Glyph aria-hidden="true" size={18} />{:else}{emoji}{/if}
            </button>
          {/each}
        </div>
      </Menu>
    </div>
    <span class="text-xs text-muted" id="{id}-icon-hint">
      One emoji, typed or chosen. Optional.
    </span>
    <FieldMessage id="{id}-icon-error" message={error("icon")} />
  </div>
  <label>
    <span class="field-label">Group</span>
    <input
      aria-describedby="{id}-group-hint{error('group') ? ` ${id}-group` : ''}"
      aria-invalid={Boolean(error("group"))}
      bind:value={group}
      class="input w-full"
      list="{id}-groups"
      maxlength={MAX_TEXT}
      name="group"
      placeholder="Other"
      type="text"
    />
    <datalist id="{id}-groups">
      {#each groups as group (group)}
        <option value={group}></option>
      {/each}
    </datalist>
    <span class="text-xs text-muted" id="{id}-group-hint">
      Pickers and Settings list categories under their group.
    </span>
    <FieldMessage id="{id}-group" message={error("group")} />
  </label>
  <div class="sm:col-span-2">
    <RadioGroup
      bind:value={kind}
      legend="Counts as"
      name="kind"
      options={[
        { value: "expense", label: KIND_LABELS.expense },
        { value: "income", label: KIND_LABELS.income },
        { value: "transfer", label: "Neither (transfer)" }
      ]}
    />
    <p class="mt-2 text-xs text-muted">
      {kind === "transfer"
        ? "Money moving between your own accounts. It counts in the balance, not in income or spending."
        : kind === "income"
          ? "Counted in Income."
          : "Counted in Spending."}
    </p>
  </div>
  {#if kind === "expense"}
    <label>
      <span class="field-label">Monthly limit</span>
      <input
        aria-describedby="{id}-limit-hint{error('monthly_limit') ? ` ${id}-limit` : ''}"
        aria-invalid={Boolean(error("monthly_limit"))}
        bind:value={limit}
        class="input w-full"
        inputmode="decimal"
        name="monthly_limit"
        placeholder="None"
        type="text"
      />
      <span class="text-xs text-muted" id="{id}-limit-hint">
        Budgets compare each month's spending with it. Leave it blank for none.
      </span>
      <FieldMessage id="{id}-limit" message={error("monthly_limit")} />
    </label>
  {/if}
  <fieldset class="sm:col-span-2">
    <legend class="field-label">Color</legend>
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
