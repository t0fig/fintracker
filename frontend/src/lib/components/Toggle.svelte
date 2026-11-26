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
    class="relative h-7 w-12 rounded-full bg-slate-300 transition-colors peer-checked:bg-primary-500 peer-focus-visible:outline-2 peer-focus-visible:outline-primary-500 after:absolute after:top-1 after:left-1 after:h-5 after:w-5 after:rounded-full after:bg-white after:transition-transform peer-checked:after:translate-x-5 dark:bg-slate-600"
  ></span>
  <span>{label}</span>
</label>
