<script lang="ts" generics="T extends string | number">
  type Option = { value: T; label: string };

  let {
    name,
    legend,
    options,
    value = $bindable()
  }: { name: string; legend: string; options: Option[]; value: T } = $props();
</script>

<fieldset>
  <legend class="field-label">{legend}</legend>
  <div class="flex flex-col gap-1">
    {#each options as option (option.value)}
      <label
        class="cursor-pointer rounded-xl px-3 py-1.5 text-center font-semibold transition-colors has-checked:bg-primary-500 has-checked:text-slate-900 has-focus-visible:outline-2 has-focus-visible:outline-primary-500 hover:bg-primary-100 dark:hover:bg-slate-700"
      >
        <input bind:group={value} class="sr-only" {name} type="radio" value={option.value} />
        {option.label}
      </label>
    {/each}
  </div>
</fieldset>
