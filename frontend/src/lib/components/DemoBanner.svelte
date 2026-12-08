<script lang="ts">
  import { FlaskConical } from "@lucide/svelte";
  import Button from "#lib/ui/Button.svelte";

  let { timeLeft }: { timeLeft: string } = $props();
</script>

<aside
  aria-label="Demo"
  class="flex flex-wrap items-center gap-x-3 gap-y-2 border-b border-line bg-subtle px-4 py-2 text-sm sm:px-6"
>
  <FlaskConical aria-hidden="true" class="shrink-0 text-muted" size={16} />
  <p class="min-w-0 flex-1">
    <span class="font-semibold">This is a private demo.</span>
    It ends in {timeLeft}, then everything in it is deleted. Please do not enter real bank data.
  </p>
  <form action="/signout" method="POST">
    <Button size="sm" type="submit" variant="secondary">End demo</Button>
  </form>
</aside>
