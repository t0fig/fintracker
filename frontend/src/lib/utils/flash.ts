import { sectionOf, type Section } from "#lib/utils/accountPaths.ts";
import { monthLabel, periodBounds, type Period } from "#lib/utils/period.ts";
import { safeReturnPath } from "#lib/utils/session.ts";
import type { ToastAction } from "#lib/utils/toasts.svelte.ts";

const MESSAGES: [Section, Record<string, string>][] = [
  [
    "recurring",
    {
      added: "Recurring transaction added.",
      modified: "Recurring transaction saved.",
      deleted: "Recurring transaction deleted."
    }
  ],
  [
    "settings",
    {
      added: "Category added.",
      modified: "Category saved.",
      deleted: "Category deleted.",
      "tag-added": "Tag added.",
      "tag-renamed": "Tag renamed.",
      "tag-merged": "Tags merged.",
      "tag-deleted": "Tag deleted.",
      "account-modified": "Account saved."
    }
  ]
];

const COMMON: Record<string, string> = {
  added: "Transaction added.",
  modified: "Transaction saved.",
  deleted: "Transaction deleted.",
  restored: "Transaction restored.",
  categorised: "Category updated.",
  "recurring-added": "Recurring transaction added.",
  "recurring-modified": "Recurring transaction saved.",
  "recurring-deleted": "Recurring transaction deleted.",
  "category-added": "Category added.",
  "category-modified": "Category saved.",
  "category-deleted": "Category deleted.",
  "account-added": "Account added.",
  "account-modified": "Account saved.",
  "account-deleted": "Account deleted."
};

export const flashMessage = (pathname: string, saved: string | null): string | undefined => {
  if (!saved) return undefined;
  const section = sectionOf(pathname);
  const local = MESSAGES.find(([name]) => name === section)?.[1];
  return local?.[saved] ?? COMMON[saved];
};

export const PROMPT_PARAMS = ["saved", "similar", "undo", "on"] as const;

type UrlLike = { pathname: string; searchParams: Iterable<[string, string]> };

export const withoutParams = (url: UrlLike, names: readonly string[]): string => {
  const kept = new URLSearchParams([...url.searchParams].filter(([name]) => !names.includes(name)));
  return url.pathname + (kept.size ? `?${kept}` : "");
};

export const outsidePeriodAction = (
  date: string | null,
  period: Period | undefined,
  listPath: string
): ToastAction | undefined => {
  if (!date || !/^\d{4}-\d{2}-\d{2}$/.test(date) || !period) return undefined;
  const { start, end } = periodBounds(period);
  if ((!start || date >= start) && (!end || date <= end)) return undefined;
  const month = date.slice(0, 7);
  return { label: `Show ${monthLabel(month)}`, href: `${listPath}?month=${month}` };
};

export const withParams = (
  value: unknown,
  params: Partial<Record<(typeof PROMPT_PARAMS)[number], string>>,
  fallback: string
): string => {
  const url = new URL(safeReturnPath(value) ?? fallback, "http://app");
  for (const name of PROMPT_PARAMS) url.searchParams.delete(name);
  for (const [name, param] of Object.entries(params)) if (param) url.searchParams.set(name, param);
  return url.pathname + url.search;
};
