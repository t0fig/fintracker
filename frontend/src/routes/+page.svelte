<script lang="ts">
  import type { Component } from "svelte";
  import type { PageData } from "./$types";
  import { FileDown, Repeat, ShieldCheck, Tags } from "@lucide/svelte";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import Dashboard from "#lib/components/Dashboard.svelte";
  import Button from "#lib/ui/Button.svelte";
  import Card from "#lib/ui/Card.svelte";
  import Toast from "#lib/ui/Toast.svelte";

  let { data }: { data: PageData } = $props();

  const signedIn = $derived(Boolean(page.data.signedIn));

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

{#if data.dashboard}
  <Dashboard currency={page.data.currentAccount?.currency ?? "USD"} data={data.dashboard} />
{:else}
  <div class="mx-auto flex max-w-5xl flex-col gap-12 px-4 py-10 sm:px-6 sm:py-16">
    {#if page.data.signInFailed}
      <div role="alert">
        <Toast message="Sign-in did not complete. Please try again." tone="error" />
      </div>
    {:else if page.data.returnTo}
      <Card class="text-center" role="status">Your session has ended. Sign in to continue.</Card>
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
        {#if signedIn}
          <Button href={resolve("/transactions")} variant="primary">Open transactions</Button>
          <Button href={resolve("/transactions/add")}>Add a transaction</Button>
        {:else}
          <form action="/signin" method="POST">
            {#if page.data.returnTo}
              <input name="returnTo" type="hidden" value={page.data.returnTo} />
            {/if}
            <Button type="submit" variant="primary">Get started</Button>
          </form>
          <Button href="https://github.com/t0fig/fintracker" rel="noreferrer" target="_blank">
            View the source
          </Button>
        {/if}
      </div>
    </section>

    <figure class="overflow-hidden rounded-card border border-line shadow-xl">
      <img
        alt="The Home page: this month's spending by category, income and spending by month, and what is coming up."
        class="w-full dark:hidden"
        height="760"
        loading="lazy"
        src="/landing/dashboard-light.jpg"
        width="1024"
      />
      <img
        alt="The Home page: this month's spending by category, income and spending by month, and what is coming up."
        class="hidden w-full dark:block"
        height="760"
        loading="lazy"
        src="/landing/dashboard-dark.jpg"
        width="1024"
      />
    </figure>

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
  </div>
{/if}
