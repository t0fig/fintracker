<script lang="ts">
  import type { MonthTotal } from "#lib/api.ts";
  import { chartScale } from "#lib/utils/dashboard.ts";
  import { formatCompact, formatMoney } from "#lib/utils/format.ts";

  let { months, currency }: { months: MonthTotal[]; currency: string } = $props();

  const HEIGHT = 120;
  const TOP = 16;
  const BAR = 14;
  const GROUP = 56;
  const slots = $derived(Math.max(6, months.length));
  const offset = $derived(((slots - months.length) * GROUP) / 2);
  const scale = $derived(chartScale(months));
  const cut = (value: number) => scale.capped && value > scale.peak;
  const height = (value: number) =>
    value <= 0 ? 0 : Math.max(2, Math.min(HEIGHT, (value / scale.peak) * HEIGHT));
  const label = (month: string) =>
    new Intl.DateTimeFormat("en-US", { month: "short", timeZone: "UTC" }).format(
      Date.parse(`${month}-01T00:00:00Z`)
    );
</script>

<figure class="flex flex-col gap-3">
  <figcaption class="flex gap-4 text-xs text-muted">
    <span class="flex items-center gap-1.5">
      <span class="size-2.5 rounded-sm bg-income"></span> Income
    </span>
    <span class="flex items-center gap-1.5">
      <span class="size-2.5 rounded-sm bg-muted"></span> Spending
    </span>
  </figcaption>
  <svg
    aria-hidden="true"
    class="w-full"
    preserveAspectRatio="xMidYMax meet"
    viewBox="0 0 {slots * GROUP} {TOP + HEIGHT + 20}"
  >
    {#each months as month, index (month.month)}
      {@const left = offset + index * GROUP}
      {@const x = left + (GROUP - 2 * BAR - 4) / 2}
      {@render bar(month.income, x, "fill-income")}
      {@render bar(month.spending, x + BAR + 4, "fill-muted")}
      <text
        class="fill-muted text-[11px]"
        text-anchor="middle"
        x={left + GROUP / 2}
        y={TOP + HEIGHT + 16}
      >
        {label(month.month)}
      </text>
    {/each}
  </svg>
  <table class="sr-only">
    <caption>Income and spending per month</caption>
    <thead>
      <tr><th scope="col">Month</th><th scope="col">Income</th><th scope="col">Spending</th></tr>
    </thead>
    <tbody>
      {#each months as month (month.month)}
        <tr>
          <th scope="row">{label(month.month)}</th>
          <td>{formatMoney(month.income, currency)}</td>
          <td>{formatMoney(month.spending, currency)}</td>
        </tr>
      {/each}
    </tbody>
  </table>
</figure>

{#snippet bar(value: number, x: number, fill: string)}
  <rect
    class={fill}
    height={height(value)}
    rx="3"
    width={BAR}
    {x}
    y={TOP + HEIGHT - height(value)}
  />
  {#if cut(value)}
    <path
      class="stroke-surface"
      d="M{x} {TOP + 14} l{BAR} -5 M{x} {TOP + 20} l{BAR} -5"
      fill="none"
      stroke-width="2"
    />
    <text class="fill-fg text-[10px]" text-anchor="middle" x={x + BAR / 2} y={TOP - 4}>
      {formatCompact(value, currency)}
    </text>
  {/if}
{/snippet}
