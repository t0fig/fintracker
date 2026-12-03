<script lang="ts">
  import { resolve } from "$app/paths";
  import { ArrowDownUp, Download, FileText, FileUp, Landmark } from "@lucide/svelte";
  import Toggle from "#lib/components/Toggle.svelte";
  import Menu from "#lib/ui/Menu.svelte";
  import { filterEntries, filterQuery, type Filter } from "#lib/utils/filters.ts";

  let { account, filter }: { account: string; filter: Filter } = $props();

  let exportEncrypted = $state(false);
</script>

<!-- eslint-disable svelte/no-navigation-without-resolve -- resolved, then a query or fragment -->
<Menu label="Import, export" class="btn-secondary border border-line">
  {#snippet trigger()}
    <ArrowDownUp aria-hidden="true" size={16} />
    <span>Import, export</span>
  {/snippet}
  <p class="menu-label">Import</p>
  <a class="menu-item" href={resolve("/a/[account=integer]/import", { account })}>
    <Landmark aria-hidden="true" size={16} /> Bank statement
  </a>
  <a
    class="menu-item"
    href="{resolve('/a/[account=integer]/import', { account })}#fintracker-heading"
  >
    <FileUp aria-hidden="true" size={16} /> Restore a Fintracker export
  </a>
  <hr />
  <p class="menu-label">Export the transactions shown</p>
  <a
    class="menu-item"
    href={resolve("/a/[account=integer]/transactions/pdf", { account }) + `?${filterQuery(filter)}`}
  >
    <FileText aria-hidden="true" size={16} /> PDF report
  </a>
  <form
    action={resolve("/a/[account=integer]/transactions/csv", { account })}
    class="flex flex-col gap-2"
    method="post"
  >
    {#each filterEntries(filter) as [name, value], index (index)}
      <input {name} type="hidden" {value} />
    {/each}
    <div class="flex flex-col gap-2 px-3 pt-1">
      <Toggle bind:checked={exportEncrypted} label="Encrypt the CSV file" name="encrypted" />
      {#if exportEncrypted}
        <label>
          <span class="sr-only">Password for the CSV file</span>
          <input
            autocomplete="new-password"
            class="input w-full"
            name="password"
            placeholder="Password"
            required
            type="password"
          />
        </label>
      {/if}
    </div>
    <button class="menu-item"><Download aria-hidden="true" size={16} /> CSV file</button>
  </form>
</Menu>
