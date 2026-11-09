<script lang="ts">
  import { getDrawerStore } from "@skeletonlabs/skeleton";

  const drawerStore = getDrawerStore();

  function drawerClose(): void {
    drawerStore.close();
  }
</script>

<nav class="list-nav p-4">
  <ul>
    <li><a href="/" on:click={drawerClose}>Homepage</a></li>
    <li><a href="/accounts" on:click={drawerClose}>Accounts</a></li>
    <li><a href="/transactions" on:click={drawerClose}>Transactions</a></li>
    <li><a href="/repetitions" on:click={drawerClose}>Scheduled Transactions</a></li>
    <li><a href="/tags" on:click={drawerClose}>Tags</a></li>
  </ul>
</nav>
