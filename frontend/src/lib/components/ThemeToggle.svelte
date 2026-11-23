<script lang="ts">
  import { browser } from "$app/environment";

  // app.html sets the class before first paint; read it once on the client.
  let dark = $state(browser && document.documentElement.classList.contains("dark"));

  function toggle() {
    dark = !dark;
    document.documentElement.classList.toggle("dark", dark);
    localStorage.setItem("theme", dark ? "dark" : "light");
  }
</script>

<button
  aria-label={dark ? "Switch to light mode" : "Switch to dark mode"}
  class="btn btn-ghost btn-sm"
  onclick={toggle}
  type="button"
>
  {dark ? "☀" : "☾"}
</button>
