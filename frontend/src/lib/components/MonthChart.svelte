<script lang="ts">
  import type { MonthTotal } from "#lib/api.ts";
  import { formatMoney } from "#lib/utils/format.ts";

  let { months, currency }: { months: MonthTotal[]; currency: string } = $props();

  const HEIGHT = 120;
  const BAR = 14;
  const GROUP = 56;
  const slots = $derived(Math.max(6, months.length));
  const offset = $derived(((slots - months.length) * GROUP) / 2);
  const peak = $derived(Math.max(1, ...months.flatMap((m) => [m.income, m.spending])));
  const height = (value: number) => Math.max(value > 0 ? 2 : 0, (value / peak) * HEIGHT);
  const label = (month: string) =>
    new Intl.DateTimeFormat("en-GB", { month: "short", timeZone: "UTC" }).format(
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
    viewBox="0 0 {slots * GROUP} {HEIGHT + 20}"
  >
    {#each months as month, index (month.month)}
      {@const left = offset + index * GROUP}
      {@const x = left + (GROUP - 2 * BAR - 4) / 2}
      <rect
        class="fill-income"
        height={height(month.income)}
        rx="3"
        width={BAR}
        {x}
        y={HEIGHT - height(month.income)}
      />
      <rect
        class="fill-muted"
        height={height(month.spending)}
        rx="3"
        width={BAR}
        x={x + BAR + 4}
        y={HEIGHT - height(month.spending)}
      />
      <text
        class="fill-muted text-[11px]"
        text-anchor="middle"
        x={left + GROUP / 2}
        y={HEIGHT + 16}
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
