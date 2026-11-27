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
        class="cursor-pointer rounded-card px-3 py-1.5 text-center font-semibold text-muted transition-colors hover:bg-subtle has-checked:bg-accent-soft has-checked:text-accent-fg has-focus-visible:outline-2 has-focus-visible:outline-accent motion-reduce:transition-none"
      >
        <input bind:group={value} class="sr-only" {name} type="radio" value={option.value} />
        {option.label}
      </label>
    {/each}
  </div>
</fieldset>
