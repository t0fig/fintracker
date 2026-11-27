<script lang="ts">
  import type { Snippet } from "svelte";
  import type { HTMLAnchorAttributes, HTMLButtonAttributes } from "svelte/elements";

  type Common = {
    variant?: "primary" | "secondary" | "ghost" | "danger";
    size?: "sm" | "md";
    icon?: boolean;
    children: Snippet;
  };
  type Props = Common &
    ((HTMLButtonAttributes & { href?: undefined }) | (HTMLAnchorAttributes & { href: string }));

  let {
    variant = "secondary",
    size = "md",
    icon = false,
    children,
    class: className,
    ...rest
  }: Props = $props();

  const classes = $derived([
    "btn",
    `btn-${variant}`,
    size === "sm" && "btn-sm",
    icon && "btn-icon",
    className
  ]);
</script>

{#if rest.href !== undefined}
  <a class={classes} {...rest as HTMLAnchorAttributes}>{@render children()}</a>
{:else}
  <button class={classes} {...rest as HTMLButtonAttributes}>{@render children()}</button>
{/if}
