<script lang="ts">
  import type { PageData } from "./$types";
  import Dashboard from "#lib/components/Dashboard.svelte";

  let { data }: { data: PageData } = $props();
</script>

<svelte:head>
  <title>Fintracker</title>
</svelte:head>

<Dashboard
  account={String(data.activeAccount.id)}
  currency={data.activeAccount.currency}
  data={data.dashboard}
/>
