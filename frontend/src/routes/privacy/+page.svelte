<script lang="ts">
  import { page } from "$app/state";

  const notice = $derived(page.data.notice);
</script>

<svelte:head>
  <title>Privacy · Fintracker</title>
</svelte:head>

<article class="mx-auto flex max-w-3xl flex-col gap-8 px-4 py-10 sm:px-6">
  <h1 class="text-2xl font-bold">Privacy</h1>

  <section aria-labelledby="who" class="flex flex-col gap-2">
    <h2 class="text-lg font-semibold" id="who">Who is responsible</h2>
    <p>
      {notice.controller}, reachable at
      <a class="underline" href="mailto:{notice.contact}">{notice.contact}</a>.
    </p>
  </section>

  <section aria-labelledby="what" class="flex flex-col gap-3">
    <h2 class="text-lg font-semibold" id="what">What is processed, and for how long</h2>
    <ul class="flex list-disc flex-col gap-2 pl-5">
      <li>
        <strong>Server logs.</strong> Each request is logged with its time, the page, the response,
        the referring page and your browser's name, with your address shortened to its network.
        Errors and failed sign-ins are logged with the full address and, for sign-ins, the username
        tried. Logs are deleted after {notice.logDays} days. Requests are also counted per address for
        a short time to slow down attacks.
      </li>
      <li>
        <strong>Signing in.</strong> The sign-in service keeps a session, including your address, until
        you sign out or it expires.
      </li>
      {#if page.data.demoEnabled}
        <li>
          <strong>The demo.</strong> A private demo account for two hours, without an email address or
          name. Everything in it is deleted when the demo ends. Please do not enter real bank data.
        </li>
      {/if}
      {#if page.data.registrationOpen}
        <li>
          <strong>Accounts.</strong> Your username, email address and the data you enter, until you ask
          for the account to be deleted.
        </li>
      {/if}
    </ul>
    <p>
      Logs rest on the legitimate interest in running a secure site (Art. 6(1)(f) GDPR); signing in,
      the demo and accounts on providing the service you ask for (Art. 6(1)(b) GDPR).
    </p>
    <p>
      There is no tracking, analytics or advertising. Only cookies needed for signing in and for
      remembering your time zone are set; your color theme and menu choice are stored in your
      browser.
    </p>
  </section>

  <section aria-labelledby="others" class="flex flex-col gap-2">
    <h2 class="text-lg font-semibold" id="others">Who else is involved</h2>
    <p>{notice.processors}</p>
  </section>

  <section aria-labelledby="rights" class="flex flex-col gap-2">
    <h2 class="text-lg font-semibold" id="rights">Your rights</h2>
    <p>
      You can ask for access to the data about you, its correction, deletion or restriction, and a
      copy in a portable format, and you can object to its use. Write to
      <a class="underline" href="mailto:{notice.contact}">{notice.contact}</a>.
      {#if notice.authority}
        You can also complain to {notice.authority}.
      {:else}
        You can also complain to a data protection authority.
      {/if}
    </p>
  </section>
</article>
