<script lang="ts">
  import { onMount, untrack } from "svelte";
  import { enhance } from "$app/forms";
  import { replaceState } from "$app/navigation";
  import { page } from "$app/state";
  import { X } from "@lucide/svelte";
  import Button from "#lib/ui/Button.svelte";
  import Toast from "#lib/ui/Toast.svelte";
  import { flashMessage } from "#lib/utils/flash.ts";
  import { createForm } from "#lib/utils/forms.svelte.ts";
  import { toasts } from "#lib/utils/toasts.svelte.ts";

  let mounted = $state(false);
  onMount(() => (mounted = true));

  const serverFlash = flashMessage(page.url.pathname, page.url.searchParams.get("saved"));
  const prompt = $derived(page.data.prompt);
  const here = $derived(page.url.pathname + page.url.search);
  const withoutPrompt = $derived.by(() => {
    const kept = [...page.url.searchParams].filter(
      ([name]) => name !== "similar" && name !== "undo"
    );
    const query = kept
      .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
      .join("&");
    return page.url.pathname + (query ? `?${query}` : "");
  });
  const acting = createForm({ focusMessages: false });
  const raised = $derived(page.url.searchParams.get("select") === "1");

  $effect(() => {
    const saved = page.url.searchParams.get("saved");
    if (!mounted || !saved) return;
    untrack(() => {
      toasts.show(flashMessage(page.url.pathname, saved));
      const query = [...page.url.searchParams]
        .filter(([name]) => name !== "saved")
        .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
        .join("&");
      // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL, already resolved
      replaceState(page.url.pathname + (query ? `?${query}` : ""), page.state);
    });
  });
</script>

<div
  class={[
    "fixed inset-x-4 z-30 mx-auto flex max-w-md flex-col gap-2 lg:bottom-6",
    raised ? "bottom-40" : "bottom-24"
  ]}
>
  {#if prompt}
    <form
      action="/transactions?/{prompt.kind}"
      class="card flex flex-wrap items-center gap-2 p-3 shadow-xl"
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
      <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL -->
      <a aria-label="Dismiss" class="btn btn-ghost btn-icon btn-sm" href={withoutPrompt}>
        <X aria-hidden="true" size={16} />
      </a>
    </form>
  {/if}
  <div aria-live="polite" class="pointer-events-none flex flex-col gap-2" role="status">
    {#if !mounted && serverFlash}
      <Toast message={serverFlash} tone="success" />
    {/if}
    {#each toasts.items as item (item.id)}
      <Toast message={item.message} tone="success" />
    {/each}
  </div>
</div>
