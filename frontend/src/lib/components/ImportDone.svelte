<script lang="ts">
  import { resolve } from "$app/paths";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import { uncategorisedCount, uncategorisedNote, type BankResult } from "#lib/utils/bankImport.ts";

  let { account, imported, summary }: { account: string; imported: BankResult; summary?: string } =
    $props();

  const uncategorisedNew = $derived(uncategorisedCount(imported));
</script>

<Card class="flex flex-col gap-3">
  <h2>Imported</h2>
  <p>{summary}</p>
  <p class="text-muted">
    {uncategorisedNote(imported.imported ?? 0, uncategorisedNew)}
  </p>
  <div class="flex flex-wrap gap-3">
    {#if uncategorisedNew > 0}
      <Button
        href="{resolve('/a/[account=integer]/transactions', {
          account
        })}?month=all&category_id=none&select=1"
        variant="primary"
      >
        Review them
      </Button>
    {/if}
    <Button href={resolve("/a/[account=integer]/transactions", { account })}>
      See transactions
    </Button>
    <Button href={resolve("/a/[account=integer]/import", { account })} variant="ghost">
      Import another file
    </Button>
  </div>
</Card>
