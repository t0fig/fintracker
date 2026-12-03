<script lang="ts">
  import FieldMessage from "#lib/components/FieldMessage.svelte";
  import { fileSizeError } from "#lib/utils/bankImport.ts";

  let {
    id,
    accept,
    error = $bindable()
  }: { id: string; accept: string; error?: string } = $props();

  const checkSize = (event: Event & { currentTarget: HTMLInputElement }) => {
    const message = fileSizeError(event.currentTarget.files?.[0]?.size);
    event.currentTarget.setCustomValidity(message);
    error = message || undefined;
  };
</script>

<input
  {accept}
  aria-describedby={error ? `${id}-error` : undefined}
  aria-invalid={Boolean(error)}
  class="input file-input w-full"
  {id}
  name="file"
  onchange={checkSize}
  required
  type="file"
/>
<FieldMessage id="{id}-error" message={error} />
