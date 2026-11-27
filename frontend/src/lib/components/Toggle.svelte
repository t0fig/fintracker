<script lang="ts">
  let {
    name,
    label,
    checked = $bindable(false)
  }: { name: string; label: string; checked?: boolean } = $props();
</script>

<label class="inline-flex cursor-pointer items-center gap-3 font-semibold">
  <input bind:checked class="peer sr-only" {name} role="switch" type="checkbox" value="true" />
  <span
    aria-hidden="true"
    class="relative h-6 w-11 rounded-full bg-line transition-colors peer-checked:bg-accent peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-accent after:absolute after:top-1 after:left-1 after:h-4 after:w-4 after:rounded-full after:bg-white after:shadow-sm after:transition-transform peer-checked:after:translate-x-5 motion-reduce:transition-none motion-reduce:after:transition-none"
  ></span>
  <span>{label}</span>
</label>
