<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";

  let { onNavigate }: { onNavigate?: () => void } = $props();

  const links = [
    { href: resolve("/"), label: "Homepage" },
    { href: resolve("/accounts"), label: "Accounts" },
    { href: resolve("/transactions"), label: "Transactions" },
    { href: resolve("/repetitions"), label: "Scheduled Transactions" },
    { href: resolve("/tags"), label: "Tags" },
    { href: resolve("/settings/categories"), label: "Categories" }
  ];

  const current = (href: string) => {
    const path = page.url.pathname;
    if (path === href) return "page";
    return href !== resolve("/") && path.startsWith(`${href}/`) ? "true" : undefined;
  };
</script>

<nav aria-label="Main" class="p-4">
  <ul class="flex flex-col gap-1">
    {#each links as link (link.href)}
      <li>
        <a
          aria-current={current(link.href)}
          class="block rounded-card px-3 py-2 font-medium text-muted hover:bg-subtle hover:text-fg aria-[current]:bg-accent-soft aria-[current]:text-accent-fg"
          href={link.href}
          onclick={onNavigate}
        >
          {link.label}
        </a>
      </li>
    {/each}
  </ul>
</nav>
