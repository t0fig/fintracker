<script lang="ts">
  import { page } from "$app/state";
</script>

<svelte:head>
  <title>Fintracker</title>
</svelte:head>

<div class="flex min-h-[calc(100vh-4rem)] items-center justify-center overflow-x-clip p-6">
  <div class="flex flex-col items-center gap-8 text-center">
    {#if page.data.signInFailed}
      <p class="alert" role="alert">Sign-in did not complete. Please try again.</p>
    {:else if page.data.returnTo}
      <p class="panel" role="status">Your session has ended. Sign in to continue.</p>
    {/if}
    <h1 class="flex flex-col items-center gap-8 text-3xl font-bold">
      <span>Welcome to</span>
      <span class="relative">
        <span aria-hidden="true" class="glow absolute inset-0 -z-10 rounded-full blur-[50px]"
        ></span>
        <img
          alt="Fintracker"
          class="w-full max-w-2xl"
          height="124"
          src="/fintracker.svg"
          width="472"
        />
      </span>
    </h1>
    <p class="text-lg">your companion to financial freedom</p>
    <a
      class="btn btn-primary"
      href="https://github.com/t0fig/fintracker"
      rel="noreferrer"
      target="_blank"
    >
      Check the source code
    </a>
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
      background: color-mix(in oklch, var(--color-primary-400) 50%, transparent);
    }
    33% {
      background: color-mix(in oklch, var(--color-rose-400) 50%, transparent);
    }
    66% {
      background: color-mix(in oklch, var(--color-orange-400) 50%, transparent);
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
