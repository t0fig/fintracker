import { goto, preloadData, pushState } from "$app/navigation";
import { page } from "$app/state";

export type DialogKind = "transaction" | "recurring" | "category" | "account";

const ROUTES: [RegExp, DialogKind][] = [
  [/^\/transactions\/(add|modify\/\d+)$/, "transaction"],
  [/^\/recurring\/(add|modify\/\d+)$/, "recurring"],
  [/^\/settings\/categories\/(new|\d+)$/, "category"],
  [/^\/accounts\/(new|\d+)$/, "account"]
];

export const dialogKind = (path: string): DialogKind | undefined =>
  ROUTES.find(([pattern]) => pattern.test(path))?.[1];

export const SAVED_MESSAGES: Record<DialogKind, Record<string, string>> = {
  transaction: {
    added: "Transaction added.",
    modified: "Transaction saved.",
    deleted: "Transaction deleted.",
    categorised: "Category updated."
  },
  recurring: {
    added: "Recurring transaction added.",
    modified: "Recurring transaction saved.",
    deleted: "Recurring transaction deleted."
  },
  category: { added: "Category added.", modified: "Category saved.", deleted: "Category deleted." },
  account: { added: "Account added.", modified: "Account saved.", deleted: "Account deleted." }
};

export const TRANSACTION_SAVED = SAVED_MESSAGES.transaction;

export const openDialog = async (event: MouseEvent & { currentTarget: HTMLAnchorElement }) => {
  if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) {
    return;
  }
  const url = new URL(event.currentTarget.href);
  const kind = dialogKind(url.pathname);
  if (!kind) return;
  event.preventDefault();
  event.currentTarget.closest<HTMLElement>("[popover]")?.hidePopover();
  const href = url.href;
  const result = await preloadData(href);
  if (result.type === "loaded" && result.status === 200) {
    const depth = (page.state.dialog?.depth ?? 0) + 1;
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the link's resolved href
    pushState(href, { dialog: { href, kind, depth, data: result.data } });
  } else {
    // eslint-disable-next-line svelte/no-navigation-without-resolve -- the link's resolved href
    await goto(href);
  }
};

export const openTransactionDialog = openDialog;
