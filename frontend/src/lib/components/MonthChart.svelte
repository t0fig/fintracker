<script lang="ts">
  import type { MonthTotal } from "#lib/api.ts";
  import { chartScale } from "#lib/utils/dashboard.ts";
  import { formatCompact, formatMoney } from "#lib/utils/format.ts";

  let { months, currency }: { months: MonthTotal[]; currency: string } = $props();

  const HEIGHT = 150;
  const TOP = 12;
  const AXIS = 48;
  const BAR = 22;
  const GAP = 6;
  const GROUP = 96;
  const slots = $derived(Math.max(5, months.length));
  const offset = $derived(AXIS + ((slots - months.length) * GROUP) / 2);
  const width = $derived(AXIS + slots * GROUP);
  const scale = $derived(chartScale(months));
  const step = $derived.by(() => {
    const half = scale.peak / 2;
    const magnitude = 10 ** Math.floor(Math.log10(half));
    return ([1, 2, 2.5, 5, 10].find((f) => f * magnitude >= half) ?? 10) * magnitude;
  });
  const top = $derived(2 * step);
  const ticks = $derived([0, step, top]);
  const cut = (value: number) => scale.capped && value > top;
  const height = (value: number) =>
    value <= 0 ? 0 : Math.max(2, Math.min(HEIGHT, (value / top) * HEIGHT));
  const tickY = (tick: number) => TOP + HEIGHT - (tick / top) * HEIGHT;
  const slotLeft = (index: number) => offset + index * GROUP;
  const barX = (index: number) => slotLeft(index) + (GROUP - 2 * BAR - GAP) / 2;
  const percentX = (x: number) => `${(x / width) * 100}%`;
  const percentY = (y: number) => `${(y / (TOP + HEIGHT)) * 100}%`;
  const label = (month: string) =>
    new Intl.DateTimeFormat("en-US", { month: "short", timeZone: "UTC" }).format(
      Date.parse(`${month}-01T00:00:00Z`)
    );
</script>

<figure class="flex flex-col gap-4">
  <figcaption class="flex gap-4 text-xs text-muted">
    <span class="flex items-center gap-1.5">
      <span class="size-2.5 rounded-full bg-income"></span> Income
    </span>
    <span class="flex items-center gap-1.5">
      <span class="size-2.5 rounded-full bg-chart"></span> Spending
    </span>
  </figcaption>
  <div aria-hidden="true">
    <div class="relative">
      <svg class="block w-full" viewBox="0 0 {width} {TOP + HEIGHT}">
        {#each ticks as tick, index (index)}
          <line
            class="stroke-line"
            stroke-dasharray={index === 0 ? undefined : "3 4"}
            x1={AXIS}
            x2={width}
            y1={tickY(tick)}
            y2={tickY(tick)}
          />
        {/each}
        {#each months as month, index (month.month)}
          {@const left = slotLeft(index)}
          <g
            class={[
              "transition-opacity",
              index < months.length - 1 && "opacity-60 hover:opacity-100"
            ]}
          >
            <title>
              {label(month.month)}: income {formatMoney(month.income, currency)}, spending {formatMoney(
                month.spending,
                currency
              )}
            </title>
            <rect fill="transparent" height={TOP + HEIGHT} width={GROUP} x={left} y="0" />
            {@render bar(month.income, barX(index), "fill-income")}
            {@render bar(month.spending, barX(index) + BAR + GAP, "fill-chart")}
          </g>
        {/each}
      </svg>
      {#each ticks as tick, index (index)}
        <span
          class="absolute -translate-y-1/2 pr-2 text-right text-[11px] whitespace-nowrap text-muted"
          style:left="0"
          style:top={percentY(tickY(tick))}
          style:width={percentX(AXIS)}
        >
          {formatCompact(tick, currency)}
        </span>
      {/each}
      {#each months as month, index (month.month)}
        {#each [month.income, month.spending] as value, side (side)}
          {#if cut(value)}
            <span
              class="absolute -translate-x-1/2 -translate-y-full text-[10px] whitespace-nowrap"
              style:left={percentX(barX(index) + side * (BAR + GAP) + BAR / 2)}
              style:top={percentY(TOP)}
            >
              {formatCompact(value, currency)}
            </span>
          {/if}
        {/each}
      {/each}
    </div>
    <div class="relative mt-2 h-4">
      {#each months as month, index (month.month)}
        <span
          class={[
            "absolute -translate-x-1/2 text-[11px]",
            index === months.length - 1 ? "font-semibold text-fg" : "text-muted"
          ]}
          style:left={percentX(slotLeft(index) + GROUP / 2)}
        >
          {label(month.month)}
        </span>
      {/each}
    </div>
  </div>
  <div class="sr-only">
    <table>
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
  </div>
</figure>

{#snippet bar(value: number, x: number, fill: string)}
  <rect
    class={["chart-bar", fill]}
    height={height(value)}
    rx="5"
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
  {/if}
{/snippet}
