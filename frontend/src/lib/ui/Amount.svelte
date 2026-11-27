<script lang="ts">
  import type { TransactionType } from "#lib/api.ts";
  import { formatMoney } from "#lib/utils/format.ts";

  let {
    amount,
    currency,
    type,
    class: className
  }: { amount: number; currency: string; type?: TransactionType; class?: string } = $props();
</script>

<span class={["amount", type === "income" && "amount-income", className]}>
  {formatMoney(amount, currency, type)}
</span>
