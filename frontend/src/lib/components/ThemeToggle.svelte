<script lang="ts">
  import { onMount } from "svelte";
  import { Moon, Sun } from "@lucide/svelte";
  import IconButton from "#lib/ui/IconButton.svelte";

  let dark = $state(false);

  // Read after mount: hydration does not repair the server-rendered icon.
  onMount(() => {
    dark = document.documentElement.classList.contains("dark");
  });

  function toggle() {
    dark = !dark;
    document.documentElement.classList.toggle("dark", dark);
    localStorage.setItem("theme", dark ? "dark" : "light");
  }
</script>

<IconButton
  icon={dark ? Sun : Moon}
  label={dark ? "Switch to light mode" : "Switch to dark mode"}
  onclick={toggle}
  type="button"
/>
