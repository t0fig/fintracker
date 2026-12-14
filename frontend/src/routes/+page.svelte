<script lang="ts">
  import type { Component } from "svelte";
  import { FileDown, Repeat, ShieldCheck, Tags } from "@lucide/svelte";
  import { page } from "$app/state";
  import { resolve } from "$app/paths";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import Toast from "#lib/ui/Toast.svelte";
  import { landingActions } from "#lib/utils/landing.ts";

  const actions = $derived(
    landingActions({
      registrationOpen: Boolean(page.data.registrationOpen),
      demoEnabled: Boolean(page.data.demoEnabled)
    })
  );

  const features: { icon: Component; title: string; text: string }[] = [
    {
      icon: Tags,
      title: "Categories that add up",
      text: "One category per transaction, grouped and colored, plus tags for everything that cuts across."
    },
    {
      icon: Repeat,
      title: "Recurring on autopilot",
      text: "Rent, salary and subscriptions appear on their dates, and you see what is coming next."
    },
    {
      icon: FileDown,
      title: "Your bank's statement, checked",
      text: "Import a CSV from your bank, match its columns and check every row before it is added."
    },
    {
      icon: ShieldCheck,
      title: "Private by design",
      text: "Self-hosted, one person per account, signed in through your own Keycloak."
    }
  ];
</script>

<svelte:head>
  <title>Fintracker</title>
</svelte:head>

<div class="mx-auto flex max-w-5xl flex-col gap-12 px-4 py-10 sm:px-6 sm:py-16">
  {#if page.data.signInFailed}
    <div role="alert">
      <Toast message="Sign-in did not complete. Please try again." tone="error" />
    </div>
  {:else if page.data.demo === "busy"}
    <div role="alert">
      <Toast message="Every demo seat is in use. Try again in a few minutes." tone="error" />
    </div>
  {:else if page.data.demo === "failed"}
    <div role="alert">
      <Toast message="The demo could not start. Please try again." tone="error" />
    </div>
  {:else if page.data.returnTo}
    <Card class="text-center" role="status">Sign in to continue to that page.</Card>
  {/if}

  <section class="flex flex-col items-center gap-6 text-center">
    <img alt="" class="size-16" height="64" src="/mark.svg" width="64" />
    <h1 class="max-w-2xl text-4xl font-bold tracking-tight sm:text-5xl">
      Know where your money goes.
    </h1>
    <p class="max-w-xl text-lg text-muted">
      Fintracker is a personal finance tracker you host yourself: income and spending by category,
      recurring payments, and reports, on your phone or desktop.
    </p>
    <div class="flex flex-wrap justify-center gap-3">
      {#if actions.primary !== "demo"}
        <form action="/signin" method="POST">
          {#if page.data.returnTo}
            <input name="returnTo" type="hidden" value={page.data.returnTo} />
          {/if}
          <Button type="submit" variant="primary">
            {actions.primary === "start" ? "Get started" : "Sign in"}
          </Button>
        </form>
      {/if}
      {#if actions.demo !== "hidden"}
        <form action="/demo" method="POST">
          <Button
            aria-describedby="demo-note"
            type="submit"
            variant={actions.demo === "primary" ? "primary" : "secondary"}
          >
            Try the demo
          </Button>
        </form>
      {/if}
      <Button href="https://github.com/t0fig/fintracker" rel="noreferrer" target="_blank">
        View the source
      </Button>
    </div>
    {#if page.data.demoEnabled}
      <p class="max-w-md text-sm text-muted" id="demo-note">
        The demo opens a private account with a year of sample data, no sign-up needed. It lasts two
        hours, then everything in it is deleted.
      </p>
    {/if}
  </section>

  {#if page.data.demoEnabled}
    <form action="/demo" method="POST">
      <button
        aria-label="Open the live demo"
        class="group relative block w-full cursor-pointer overflow-hidden rounded-card border border-line shadow-xl transition-[translate,box-shadow] duration-200 hover:-translate-y-0.5 hover:shadow-2xl focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-accent motion-reduce:transition-none motion-reduce:hover:translate-y-0"
        type="submit"
      >
        {@render preview("")}
        <span
          aria-hidden="true"
          class="btn btn-primary btn-sm pointer-events-none absolute right-4 bottom-4 shadow-lg"
        >
          Try it live
        </span>
      </button>
    </form>
  {:else}
    <figure class="overflow-hidden rounded-card border border-line shadow-xl">
      {@render preview(
        "The Home page: this month's net beside spending and income, and income and spending by month."
      )}
    </figure>
  {/if}

  <section aria-label="Features" class="grid grid-cols-1 gap-4 sm:grid-cols-2">
    {#each features as feature (feature.title)}
      <Card class="flex gap-4">
        <span
          class="grid size-10 shrink-0 place-items-center rounded-full bg-accent-soft text-accent-fg"
        >
          <feature.icon aria-hidden="true" size={20} />
        </span>
        <div>
          <h2>{feature.title}</h2>
          <p class="mt-1 text-muted">{feature.text}</p>
        </div>
      </Card>
    {/each}
  </section>

  <p class="text-center text-xs text-muted">
    Fintracker is open source under the MIT License.
    <a class="underline" href="/third-party-licenses.md" rel="external">Third-party licenses</a>
    {#if page.data.privacyPage}
      <span aria-hidden="true">|</span>
      <a class="underline" href={resolve("/privacy")}>Privacy</a>
    {/if}
  </p>
</div>

{#snippet preview(alt: string)}
  <img
    {alt}
    class="block w-full dark:hidden"
    height="510"
    loading="lazy"
    src="/landing/dashboard-light.jpg"
    width="896"
  />
  <img
    {alt}
    class="hidden w-full dark:block"
    height="510"
    loading="lazy"
    src="/landing/dashboard-dark.jpg"
    width="896"
  />
{/snippet}
