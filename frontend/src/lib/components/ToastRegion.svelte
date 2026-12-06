<script lang="ts">
  import { onMount } from "svelte";
  import { enhance } from "$app/forms";
  import { afterNavigate, replaceState } from "$app/navigation";
  import { resolve } from "$app/paths";
  import { page } from "$app/state";
  import { X } from "@lucide/svelte";
  import Button from "#lib/ui/Button.svelte";
  import Toast from "#lib/ui/Toast.svelte";
  import { flashMessage, outsidePeriodAction, withoutParams } from "#lib/utils/flash.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { pageAccount } from "#lib/utils/pageAccount.ts";
  import type { Prompt } from "#lib/utils/prompts.ts";
  import { toasts } from "#lib/utils/toasts.svelte.ts";

  let mounted = $state(false);
  onMount(() => (mounted = true));

  const notice = (url: {
    pathname: string;
    searchParams: { get(name: string): string | null };
  }) => {
    const saved = url.searchParams.get("saved");
    const action =
      /^\/a\/\d+\/transactions$/.test(url.pathname) && (saved === "added" || saved === "modified")
        ? outsidePeriodAction(url.searchParams.get("on"), page.data.period, url.pathname)
        : undefined;
    return { message: flashMessage(url.pathname, saved), action };
  };

  const serverNotice = notice(page.url);
  let dismissed = $state(false);
  const prompt: Prompt | undefined = $derived(dismissed ? undefined : page.data.prompt);
  const withoutPrompt = $derived(withoutParams(page.url, ["similar", "undo"]));
  const here = $derived(withoutPrompt);
  const acting = createForm({ focusMessages: false });
  const raised = $derived(page.url.searchParams.get("select") === "1");

  afterNavigate(({ type, from, to }) => {
    if (type === "popstate" || !to) return;
    if (from?.url.pathname !== to.url.pathname) toasts.clearErrors();
    const { message, action } = notice(to.url);
    toasts.show(message, { action });
    dismissed = false;
    const transient = ["saved", "on", "undo"];
    if (transient.some((name) => to.url.searchParams.has(name))) {
      // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL, already resolved
      replaceState(withoutParams(to.url, transient), page.state);
    }
  });
</script>

<div
  class={[
    "pointer-events-none fixed inset-x-4 z-30 mx-auto flex max-w-md flex-col gap-2",
    raised ? "bottom-40 lg:bottom-24" : "bottom-24 lg:bottom-6"
  ]}
>
  <div aria-live="assertive" class="flex flex-col gap-2" role="alert">
    {#each toasts.items.filter((item) => item.tone === "error") as item (item.id)}
      <div class="toast-in pointer-events-auto">
        <Toast message={item.message} ondismiss={() => toasts.dismiss(item.id)} tone="error" />
      </div>
    {/each}
  </div>
  <div aria-live="polite" class="flex flex-col gap-2" role="status">
    {#if !mounted && serverNotice.message}
      <div class="pointer-events-auto">
        <Toast action={serverNotice.action} message={serverNotice.message} tone="success" />
      </div>
    {/if}
    {#each toasts.items.filter((item) => item.tone === "success") as item (item.id)}
      <div class="toast-in pointer-events-auto">
        <Toast
          action={item.action}
          message={item.message}
          ondismiss={() => toasts.dismiss(item.id)}
          tone="success"
        />
      </div>
    {/each}
  </div>
  {#if prompt}
    <form
      action="{resolve('/a/[account=integer]/transactions', {
        account: pageAccount()
      })}?/{prompt.kind}"
      class="toast-in pointer-events-auto card flex flex-wrap items-center gap-2 p-3 shadow-xl"
      method="post"
      use:enhance={acting.enhance}
    >
      <input name="return_to" type="hidden" value={here} />
      {#if prompt.kind === "similar"}
        <input name="id" type="hidden" value={prompt.id} />
        <p class="min-w-0 flex-1 text-sm">
          Set <strong>{prompt.category}</strong> on {prompt.count === 1
            ? "the other uncategorized transaction"
            : `the ${prompt.count} other uncategorized transactions`} from
          <strong>{prompt.payee}</strong>?
        </p>
        <Button aria-busy={acting.pending} disabled={acting.pending} size="sm" variant="primary">
          Apply
        </Button>
      {:else}
        <input name="token" type="hidden" value={prompt.token} />
        <p class="min-w-0 flex-1 text-sm"><strong>{prompt.payee}</strong> deleted.</p>
        <Button aria-busy={acting.pending} disabled={acting.pending} size="sm" variant="primary">
          Undo
        </Button>
      {/if}
      <!-- eslint-disable svelte/no-navigation-without-resolve -- the current URL -->
      <a
        aria-label="Dismiss"
        class="btn btn-ghost btn-icon btn-sm"
        href={withoutPrompt}
        onclick={(event) => {
          event.preventDefault();
          dismissed = true;
        }}
      >
        <X aria-hidden="true" size={16} />
      </a>
      <!-- eslint-enable svelte/no-navigation-without-resolve -->
    </form>
  {/if}
</div>
