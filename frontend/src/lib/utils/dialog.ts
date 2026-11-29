import { goto, preloadData, pushState } from "$app/navigation";
import type { TransactionFormData } from "#lib/components/TransactionForm.svelte";

export const TRANSACTION_SAVED: Record<string, string> = {
  added: "Transaction added.",
  modified: "Transaction saved.",
  deleted: "Transaction deleted.",
  categorised: "Category updated."
};

export const openTransactionDialog = async (
  event: MouseEvent & { currentTarget: HTMLAnchorElement }
) => {
  if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
    return;
  }
  event.preventDefault();
  const { href } = event.currentTarget;
  const result = await preloadData(href);
  if (result.type === "loaded" && result.status === 200) {
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the link's resolved href
    pushState(href, { dialog: { href, data: result.data as TransactionFormData } });
  } else {
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the link's resolved href
    await goto(href);
  }
};
