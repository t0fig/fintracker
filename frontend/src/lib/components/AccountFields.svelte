<script lang="ts">
  import { MAX_TEXT } from "#lib/api.ts";
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { fieldError } from "#lib/utils/forms.svelte.ts";

  let {
    name = "",
    currency = "USD",
    errors = []
  }: { name?: string; currency?: string; errors?: { field: string; message: string }[] } = $props();

  const id = $props.id();
  const nameError = $derived(fieldError(errors, "name"));
  const currencyError = $derived(fieldError(errors, "currency"));
  const names = new Intl.DisplayNames(["en-US"], { type: "currency" });
  const CURRENCIES = Intl.supportedValuesOf("currency").map((code) => ({
    code,
    label: `${code}, ${names.of(code) ?? code}`
  }));
</script>

<div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
  <label>
    <span class="field-label">Name</span>
    <input
      aria-describedby={nameError ? `${id}-name` : undefined}
      aria-invalid={Boolean(nameError)}
      class="input w-full"
      maxlength={MAX_TEXT}
      name="name"
      required
      type="text"
      value={name}
    />
    <FieldMessage id="{id}-name" message={nameError} />
  </label>
  <label>
    <span class="field-label">Currency</span>
    <select
      aria-describedby="{id}-currency-hint{currencyError ? ` ${id}-currency` : ''}"
      aria-invalid={Boolean(currencyError)}
      class="input w-full"
      name="currency"
    >
      {#each CURRENCIES as option (option.code)}
        <option selected={option.code === currency.toUpperCase()} value={option.code}>
          {option.label}
        </option>
      {/each}
    </select>
    <span class="text-xs text-muted" id="{id}-currency-hint">
      For display only; amounts are not converted.
    </span>
    <FieldMessage id="{id}-currency" message={currencyError} />
  </label>
</div>
