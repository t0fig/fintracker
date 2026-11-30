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
  const CURRENCIES = ["USD", "EUR", "GBP", "CAD", "AUD", "CHF", "JPY", "SEK", "NOK", "DKK"];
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
    <input
      aria-describedby="{id}-currency-hint{currencyError ? ` ${id}-currency` : ''}"
      aria-invalid={Boolean(currencyError)}
      autocapitalize="characters"
      class="input w-full uppercase"
      list="{id}-currencies"
      maxlength="3"
      name="currency"
      type="text"
      value={currency}
    />
    <datalist id="{id}-currencies">
      {#each CURRENCIES as code (code)}
        <option value={code}></option>
      {/each}
    </datalist>
    <span class="text-xs text-muted" id="{id}-currency-hint">
      For display only; amounts are not converted.
    </span>
    <FieldMessage id="{id}-currency" message={currencyError} />
  </label>
</div>
