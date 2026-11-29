import { replaceState } from "$app/navigation";
import { page } from "$app/state";
import { untrack } from "svelte";

export const savedNotice = (messages: Record<string, string>) => {
  let message: string | undefined = $state(messages[page.url.searchParams.get("saved") ?? ""]);
  let shown: { from: string; to: string } | undefined;

  $effect(() => {
    const href = page.url.href;
    if (shown && (href === shown.from || href === shown.to)) return;
    const key = page.url.searchParams.get("saved");
    if (!key) {
      if (shown) message = undefined;
      shown = undefined;
      return;
    }
    const query = [...page.url.searchParams]
      .filter(([name]) => name !== "saved")
      .map(([name, value]) => `${encodeURIComponent(name)}=${encodeURIComponent(value)}`)
      .join("&");
    const to = `${page.url.origin}${page.url.pathname}${query ? `?${query}` : ""}`;
    message = messages[key];
    shown = { from: href, to };
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the current URL, already resolved
    untrack(() => replaceState(to, page.state));
  });

  return {
    get current() {
      return message ? { successMsg: message } : undefined;
    }
  };
};
