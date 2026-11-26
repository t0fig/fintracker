<script lang="ts">
  import { page } from "$app/state";
</script>

<div class="flex h-full items-center justify-center p-6">
  <div class="flex flex-col items-center gap-8 text-center">
    {#if page.data.signInFailed}
      <p class="alert" role="alert">Sign-in did not complete. Please try again.</p>
    {/if}
    <h1 class="text-3xl font-bold">Welcome to</h1>
    <figure class="relative">
      <div aria-hidden="true" class="glow absolute inset-0 -z-10 rounded-full blur-[50px]"></div>
      <img
        alt="Fintracker"
        class="w-full max-w-2xl"
        height="124"
        src="/fintracker.svg"
        width="472"
      />
    </figure>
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
