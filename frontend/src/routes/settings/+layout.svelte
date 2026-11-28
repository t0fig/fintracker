<script lang="ts">
  import type { Snippet } from "svelte";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { navCurrent } from "#lib/utils/nav.ts";

  let { children }: { children: Snippet } = $props();

  const sections = [
    { href: resolve("/settings/accounts"), label: "Accounts" },
    { href: resolve("/settings/categories"), label: "Categories" },
    { href: resolve("/settings/tags"), label: "Tags" }
  ];
</script>

<div class="mx-auto flex max-w-3xl flex-col px-4 pt-6 sm:px-6">
  <nav aria-label="Settings" class="flex gap-1 border-b border-line">
    {#each sections as section (section.href)}
      <a
        aria-current={navCurrent(page.url.pathname, section.href)}
        class="-mb-px border-b-2 border-transparent px-3 py-2 font-medium text-muted hover:text-fg aria-[current]:border-accent aria-[current]:text-accent-fg"
        href={section.href}
      >
        {section.label}
      </a>
    {/each}
  </nav>
</div>
{@render children()}
