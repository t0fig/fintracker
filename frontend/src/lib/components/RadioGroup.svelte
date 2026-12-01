<script lang="ts" generics="T extends string | number">
  type Option = { value: T; label: string };

  let {
    name,
    legend,
    options,
    value = $bindable(),
    hideLegend = false
  }: { name: string; legend: string; options: Option[]; value: T; hideLegend?: boolean } = $props();
</script>

<fieldset>
  <legend class={["field-label", hideLegend && "sr-only"]}>{legend}</legend>
  <div class="flex flex-wrap gap-0.5 rounded-card border border-line bg-subtle p-0.5">
    {#each options as option (option.value)}
      <label
        class="flex-1 cursor-pointer rounded-[calc(var(--radius-card)-2px)] px-3 py-1.5 text-center text-sm font-semibold whitespace-nowrap text-muted transition-colors hover:text-fg has-checked:bg-surface has-checked:text-accent-fg has-checked:shadow-card has-focus-visible:outline-2 has-focus-visible:outline-accent motion-reduce:transition-none dark:has-checked:bg-accent-soft dark:has-checked:ring-1 dark:has-checked:ring-accent"
      >
        <input bind:group={value} class="sr-only" {name} type="radio" value={option.value} />
        {option.label}
      </label>
    {/each}
  </div>
</fieldset>
