import { replaceState } from "$app/navigation";
import { page } from "$app/state";
import { onMount } from "svelte";

export const savedNotice = (messages: Record<string, string>) => {
  const key = page.url.searchParams.get("saved");
  onMount(() => {
    if (!key) return;
    const url = new URL(page.url.href);
    url.searchParams.delete("saved");
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL, already resolved
    replaceState(url, page.state);
  });
  return key && messages[key] ? { successMsg: messages[key] } : undefined;
};
