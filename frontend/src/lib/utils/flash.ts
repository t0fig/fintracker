import { safeReturnPath } from "#lib/utils/session.ts";

const MESSAGES: [RegExp, Record<string, string>][] = [
  [
    /^\/recurring/,
    {
      added: "Recurring transaction added.",
      modified: "Recurring transaction saved.",
      deleted: "Recurring transaction deleted."
    }
  ],
  [
    /^\/settings/,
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
  const local = MESSAGES.find(([pattern]) => pattern.test(pathname))?.[1];
  return local?.[saved] ?? COMMON[saved];
};

export const PROMPT_PARAMS = ["saved", "similar", "undo"] as const;

export const withParams = (
  value: unknown,
  params: Partial<Record<(typeof PROMPT_PARAMS)[number], string>>
): string => {
  const url = new URL(safeReturnPath(value) ?? "/transactions", "http://app");
  for (const name of PROMPT_PARAMS) url.searchParams.delete(name);
  for (const [name, param] of Object.entries(params)) if (param) url.searchParams.set(name, param);
  return url.pathname + url.search;
};
