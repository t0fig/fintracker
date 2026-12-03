import { resolve } from "$app/paths";
import type { Category } from "#lib/api.ts";
import { groupCategories, type CategoryGroup } from "#lib/utils/categories.ts";
import { filterEntries, filterQuery, type Filter } from "#lib/utils/filters.ts";
import { withoutParams } from "#lib/utils/flash.ts";
import { formatMoney } from "#lib/utils/format.ts";
import type { Day } from "#lib/utils/ledger.ts";
import { ALL_TIME, monthLabel, shiftMonth, type Period } from "#lib/utils/period.ts";

export const listQuery = (filter: Filter, extra: [string, string][] = []): string => {
  const query = filterQuery(filter);
  for (const [key, value] of extra) query.set(key, value);
  return query.toString();
};

export const listHref = (account: string, query: string) =>
  query
    ? resolve(`/a/[account=integer]/transactions?${query}`, { account })
    : resolve("/a/[account=integer]/transactions", { account });

export const monthFilter = (filter: Filter, month: string, thisMonth: string): Filter => ({
  ...filter,
  month: month === thisMonth ? "" : month,
  start: "",
  end: ""
});

export const clearedFilter = (filter: Filter): Filter => ({
  ...filter,
  q: "",
  min: "",
  max: "",
  type: "",
  category_id: [],
  tags: []
});

export const hasFilters = (filter: Filter): boolean =>
  filterEntries(filter, ["month", "start", "end"]).length > 0;

export const periodName = (period: Period): string =>
  period.kind === "month"
    ? monthLabel(period.month)
    : period.kind === "all"
      ? "All time"
      : "Custom range";

export const noMatchesText = (period: Period): string =>
  period.kind === "all"
    ? "Nothing matches the search or filters."
    : `Nothing in ${periodName(period)} matches the search or filters.`;

export type Preset = { label: string; filter: Filter; current: boolean };

export const periodPresets = (period: Period, filter: Filter, thisMonth: string): Preset[] => {
  const lastMonth = shiftMonth(thisMonth, -1);
  const isMonth = (month: string) => period.kind === "month" && period.month === month;
  return [
    {
      label: "This month",
      filter: monthFilter(filter, thisMonth, thisMonth),
      current: isMonth(thisMonth)
    },
    {
      label: "Last month",
      filter: monthFilter(filter, lastMonth, thisMonth),
      current: isMonth(lastMonth)
    },
    {
      label: "All time",
      filter: { ...filter, month: ALL_TIME, start: "", end: "" },
      current: period.kind === "all"
    }
  ];
};

export const categoryFilterLabel = (ids: string[], categories: Category[]): string | undefined => {
  const names = ids.map((id) =>
    id === "none"
      ? "Uncategorized"
      : (categories.find((category) => category.id === Number(id))?.name ?? "Unknown")
  );
  return names.length > 1 ? `${names.length} selected` : names[0];
};

export const amountFilterLabel = (
  min: string,
  max: string,
  currency: string
): string | undefined => {
  const show = (value: string) => formatMoney(Number(value), currency);
  if (min && max) return `${show(min)} to ${show(max)}`;
  if (min) return `from ${show(min)}`;
  if (max) return `up to ${show(max)}`;
  return undefined;
};

export const rowDetails = (category: Category | undefined, memo: string, tags: string[]): string =>
  [category?.name, memo, ...tags.map((tag) => `#${tag}`)].filter(Boolean).join(" · ");

export const opensMonth = (days: Day[], index: number): boolean =>
  index === 0 || days[index - 1].date.slice(0, 7) !== days[index].date.slice(0, 7);

const PROMPTS = ["saved", "on", "undo", "similar"];

export const actionQuery = (url: {
  pathname: string;
  searchParams: Iterable<[string, string]>;
}): string => {
  const query = withoutParams(url, PROMPTS).slice(url.pathname.length);
  return query ? `${query}&` : "?";
};

export const bulkCategoryGroups = (categories: Category[], types: string[]): CategoryGroup[] =>
  types.length === 1 && (types[0] === "income" || types[0] === "expense")
    ? groupCategories(categories, types[0])
    : types.length > 1
      ? groupCategories(categories.filter((category) => category.kind === "transfer"))
      : groupCategories(categories);

export const bulkProblem = (form: FormData): string | undefined =>
  form.getAll("ids").length === 0
    ? "Tick at least one transaction."
    : form.get("category_id")
      ? undefined
      : "Choose a category.";

export const selectionLabel = (count: number, total: number, shown: number): string =>
  `${count} selected${total > shown ? ` of ${shown} shown` : ""}`;
