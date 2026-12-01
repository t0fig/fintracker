<script lang="ts">
  import { CircleAlert, CircleCheck, X } from "@lucide/svelte";
  import type { ToastAction } from "#lib/utils/toasts.svelte.ts";

  let {
    tone,
    message,
    action,
    ondismiss
  }: {
    tone: "success" | "error";
    message: string;
    action?: ToastAction;
    ondismiss?: () => void;
  } = $props();
</script>

<div
  class={[
    "flex items-center justify-center gap-2",
    tone === "success" ? "notice" : "alert",
    ondismiss && "py-1.5 pr-1.5 shadow-lg"
  ]}
>
  {#if tone === "success"}
    <CircleCheck aria-hidden="true" class="shrink-0" size={16} />
  {:else}
    <CircleAlert aria-hidden="true" class="shrink-0" size={16} />
  {/if}
  <p class={["min-w-0", ondismiss && "flex-1 text-left"]}>{message}</p>
  {#if action}
    <!-- eslint-disable-next-line svelte/no-navigation-without-resolve -- an app path built by the caller -->
    <a class="btn btn-secondary btn-sm shrink-0" href={action.href}>{action.label}</a>
  {/if}
  {#if ondismiss}
    <button
      aria-label="Dismiss"
      class="btn btn-ghost btn-icon btn-sm shrink-0"
      onclick={ondismiss}
      type="button"
    >
      <X aria-hidden="true" size={16} />
    </button>
  {/if}
</div>
