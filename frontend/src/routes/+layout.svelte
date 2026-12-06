<script lang="ts">
  import "../app.css";
  import type { Snippet } from "svelte";
  import { page } from "$app/state";
  import { resolve } from "$app/paths";
  import AccountSwitcher from "#lib/components/AccountSwitcher.svelte";
  import DemoBanner from "#lib/components/DemoBanner.svelte";
  import Sidebar from "#lib/components/Sidebar.svelte";
  import SidebarToggle from "#lib/components/SidebarToggle.svelte";
  import TabBar from "#lib/components/TabBar.svelte";
  import ThemeToggle from "#lib/components/ThemeToggle.svelte";
  import DialogHost from "#lib/components/DialogHost.svelte";
  import LoadingBar from "#lib/components/LoadingBar.svelte";
  import ToastRegion from "#lib/components/ToastRegion.svelte";
  import UserMenu from "#lib/components/UserMenu.svelte";
  import Button from "#lib/ui/Button.svelte";
  import { onMount } from "svelte";
  import { onNavigate } from "$app/navigation";
  import { TIME_ZONE_COOKIE } from "#lib/utils/period.ts";

  let { children }: { children: Snippet } = $props();

  const signedIn = $derived(Boolean(page.data.signedIn));

  onNavigate((navigation) => {
    if (
      !document.startViewTransition ||
      matchMedia("(prefers-reduced-motion: reduce)").matches ||
      navigation.from?.url.pathname === navigation.to?.url.pathname
    )
      return;
    return new Promise((resolve) => {
      document.startViewTransition(async () => {
        resolve();
        await navigation.complete;
      });
    });
  });

  onMount(() => {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    if (zone)
      document.cookie = `${TIME_ZONE_COOKIE}=${zone}; path=/; max-age=31536000; samesite=lax`;
    const own = () =>
      document.querySelectorAll("form:not([novalidate])").forEach((form) => {
        (form as HTMLFormElement).noValidate = true;
      });
    own();
    const observer = new MutationObserver(own);
    observer.observe(document.body, { childList: true, subtree: true });
    return () => observer.disconnect();
  });
</script>

<LoadingBar />

<div class="flex min-h-screen">
  <a
    class="sr-only z-30 rounded-card bg-accent px-3 py-2 font-semibold text-on-accent focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
    href="#main"
  >
    Skip to content
  </a>
  {#if signedIn}
    <aside
      class="sidebar sticky top-0 hidden h-screen shrink-0 overflow-x-hidden overflow-y-auto border-r border-line bg-surface lg:block"
      id="sidebar"
    >
      <Sidebar />
    </aside>
  {/if}
  <div class="flex min-w-0 flex-1 flex-col">
    <header
      class="sticky top-0 z-10 flex h-14 items-center gap-2 border-b border-line bg-surface/90 px-4 backdrop-blur"
    >
      {#if signedIn}
        <SidebarToggle />
      {/if}
      <a
        class={["flex items-center gap-2 text-base font-bold", signedIn && "lg:hidden"]}
        href={page.data.activeAccount
          ? resolve("/a/[account=integer]", { account: String(page.data.activeAccount.id) })
          : resolve("/")}
      >
        <img alt="" height="24" src="/mark.svg" width="24" />
        <span class={[signedIn && "sr-only sm:not-sr-only"]}>Fintracker</span>
      </a>
      {#if signedIn}
        <AccountSwitcher />
      {/if}
      <span class="flex-1"></span>
      <ThemeToggle />
      {#if signedIn}
        <UserMenu />
      {:else}
        <form action="/signin" method="POST">
          {#if page.data.returnTo}
            <input name="returnTo" type="hidden" value={page.data.returnTo} />
          {/if}
          <Button class="whitespace-nowrap" size="sm" type="submit" variant="primary">
            Sign in
          </Button>
        </form>
      {/if}
    </header>
    <main class={["min-w-0 flex-1", signedIn && "pb-20 lg:pb-0"]} id="main" tabindex="-1">
      {#if page.data.demoTimeLeft}
        <DemoBanner timeLeft={page.data.demoTimeLeft} />
      {/if}
      {@render children()}
    </main>
  </div>
  {#if signedIn}
    <TabBar />
    <DialogHost />
    <ToastRegion />
  {/if}
</div>
