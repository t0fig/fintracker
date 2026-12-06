<script lang="ts">
  import { onMount } from "svelte";
  import { PanelLeftClose, PanelLeftOpen } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";
  import { readSidebar, sidebar, toggleSidebar } from "#lib/utils/sidebar.svelte.ts";

  onMount(readSidebar);
</script>

<IconButton
  aria-controls="sidebar"
  aria-expanded={!sidebar.collapsed}
  aria-hidden={sidebar.mounted ? undefined : "true"}
  class={["hidden lg:inline-flex", !sidebar.mounted && "invisible"]}
  icon={sidebar.collapsed ? PanelLeftOpen : PanelLeftClose}
  label={sidebar.collapsed ? "Expand sidebar" : "Collapse sidebar"}
  onclick={toggleSidebar}
  tabindex={sidebar.mounted ? undefined : -1}
  type="button"
/>
