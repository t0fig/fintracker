<script lang="ts">
  import { page } from "$app/state";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import Toast from "#lib/ui/Toast.svelte";
</script>

<svelte:head>
  <title>Fintracker</title>
</svelte:head>

<div class="flex min-h-[calc(100vh-4rem)] items-center justify-center overflow-x-clip p-6">
  <div class="flex flex-col items-center gap-8 text-center">
    {#if page.data.signInFailed}
      <div role="alert">
        <Toast message="Sign-in did not complete. Please try again." tone="error" />
      </div>
    {:else if page.data.returnTo}
      <Card role="status">Your session has ended. Sign in to continue.</Card>
    {/if}
    <h1 class="flex flex-col items-center gap-6 text-3xl font-bold">
      <span>Welcome to</span>
      <span class="relative flex items-center gap-4 text-5xl tracking-tight">
        <span aria-hidden="true" class="glow absolute inset-0 -z-10 rounded-full blur-[50px]"
        ></span>
        <img alt="" class="size-16" height="64" src="/mark.svg" width="64" />
        Fintracker
      </span>
    </h1>
    <p class="text-lg text-muted">your companion to financial freedom</p>
    <Button
      href="https://github.com/t0fig/fintracker"
      rel="noreferrer"
      target="_blank"
      variant="primary"
    >
      Check the source code
    </Button>
  </div>
</div>

<style>
  .glow {
    animation:
      pulse 5s cubic-bezier(0, 0, 0, 0.5) infinite,
      glow 5s linear infinite;
  }

  @keyframes glow {
    0%,
    100% {
      background: color-mix(in oklch, var(--accent) 40%, transparent);
    }
    50% {
      background: color-mix(in oklch, var(--income) 30%, transparent);
    }
  }

  @keyframes pulse {
    50% {
      transform: scale(1.5);
    }
  }

  @media (prefers-reduced-motion: reduce) {
    .glow {
      animation: none;
    }
  }
</style>
