<script lang="ts">
  import { resolve } from "$app/paths";
  import { page } from "$app/state";

  let { onNavigate }: { onNavigate?: () => void } = $props();

  const links = [
    { href: resolve("/"), label: "Homepage" },
    { href: resolve("accounts"), label: "Accounts" },
    { href: resolve("transactions"), label: "Transactions" },
    {
      href: resolve("repetitions"),
      label: "Scheduled Transactions"
    },
    { href: resolve("tags"), label: "Tags" }
  ];
</script>

<nav aria-label="Main" class="p-4">
  <ul class="flex flex-col gap-1">
    {#each links as link (link.href)}
      <li>
        <a
          aria-current={page.url.pathname === link.href ? "page" : undefined}
          class="block rounded-xl px-3 py-2 font-semibold hover:bg-primary-100 aria-[current=page]:bg-primary-500 aria-[current=page]:text-slate-900 dark:hover:bg-slate-700"
          href={link.href}
          onclick={onNavigate}
        >
          {link.label}
        </a>
      </li>
    {/each}
  </ul>
</nav>
