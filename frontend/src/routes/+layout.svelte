<script lang="ts">
  import '../app.postcss';
  import {
    AppBar,
    AppShell,
    Drawer,
    getDrawerStore,
    initializeStores,
    LightSwitch
  } from '@skeletonlabs/skeleton';
  import Navigation from '$lib/components/Navigation.svelte';
  import {page} from "$app/stores"
  import {SignIn, SignOut} from "@auth/sveltekit/components"

  initializeStores();
  const drawerStore = getDrawerStore();

  function drawerOpen(): void {
    drawerStore.open({});
  }
</script>
{#if ($page.data.session)}
  <Drawer>
    <Navigation/>
  </Drawer>
{/if}
<AppShell slotSidebarLeft={'bg-surface-500/5 w-0' + ($page.data.session ? ' lg:w-64': '')}>
  <svelte:fragment slot="header">
    <AppBar>
      <div class="flex justify-end font-bold">
        {#if ($page.data.currentAccount)}
          <span
              class="badge-glass p-2 bg-surface-200-700-token rounded-2xl text-xs lg:text-base">Account: {$page.data.currentAccount.name}</span>
        {/if}
      </div>
      <svelte:fragment slot="lead">
        <div class="flex items-center">
          {#if ($page.data.session)}
            <button class="lg:hidden btn btn-sm mr-4" on:click={drawerOpen}>
              <span>
                  <svg class="fill-token w-4 h-4" viewBox="0 0 100 80">
                      <rect height="20" width="100"/>
                      <rect height="20" width="100" y="30"/>
                      <rect height="20" width="100" y="60"/>
                  </svg>
              </span>
            </button>
          {/if}
          <strong class="text-xl uppercase hidden lg:contents">Fintracker</strong>
        </div>
      </svelte:fragment>
      <svelte:fragment slot="trail">
        {#if $page.data.session}
          <SignOut>
            <div
                class="btn btn-sm variant-ghost-surface"
                slot="submitButton"
            >
              Sign out
            </div>
          </SignOut>
        {:else}
          <SignIn>
            <div
                class="btn btn-sm variant-ghost-surface"
                slot="submitButton"
            >
              Sign in
            </div>
          </SignIn>
        {/if}
        <LightSwitch/>
      </svelte:fragment>
    </AppBar>
  </svelte:fragment>
  <svelte:fragment slot="sidebarLeft">
    <Navigation/>
  </svelte:fragment>
  <slot/>
</AppShell>
