<script lang="ts">
  import type { Component } from "svelte";
  import type { HTMLButtonAttributes } from "svelte/elements";
  import Button from "#lib/ui/Button.svelte";

  type Props = HTMLButtonAttributes & {
    icon: Component<{ size?: number; "aria-hidden"?: boolean | "true" }>;
    label: string;
    variant?: "primary" | "secondary" | "ghost" | "danger";
    size?: "sm" | "md";
  };

  let { icon: Icon, label, variant = "ghost", size = "md", ...rest }: Props = $props();
</script>

<Button aria-label={label} icon {size} title={label} {variant} {...rest}>
  <Icon aria-hidden="true" size={size === "sm" ? 16 : 18} />
</Button>
