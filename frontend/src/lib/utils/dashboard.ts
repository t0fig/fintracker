import type { Category, MonthTotal } from "#lib/api.ts";
import { monthBounds, shiftMonth } from "#lib/utils/period.ts";

export type CategoryShare = {
  key: string;
  name: string;
  category?: Category;
  filter?: string;
  amount: number;
  share: number;
};

export const categoryShares = (
  totals: { category_id: number | null; amount: number }[],
  categories: Category[],
  limit = 6
): CategoryShare[] => {
  const sum = totals.reduce((total, row) => total + row.amount, 0);
  if (sum <= 0) return [];
  const byId = new Map(categories.map((category) => [category.id, category]));
  const sorted = [...totals].sort((a, b) => b.amount - a.amount);
  const shown = sorted.length > limit ? sorted.slice(0, limit - 1) : sorted;
  const rest = sorted.slice(shown.length);
  const lines: CategoryShare[] = shown.map((row) => {
    const category = row.category_id === null ? undefined : byId.get(row.category_id);
    return {
      key: String(row.category_id ?? "none"),
      name: row.category_id === null ? "Uncategorized" : (category?.name ?? "Unknown"),
      category,
      filter: row.category_id === null ? "none" : String(row.category_id),
      amount: row.amount,
      share: row.amount / sum
    };
  });
  if (rest.length > 0) {
    const amount = rest.reduce((total, row) => total + row.amount, 0);
    lines.push({ key: "rest", name: "Everything else", amount, share: amount / sum });
  }
  return lines;
};

export const compareToLastMonth = (
  current: number,
  previous: number,
  previousName: string,
  format: (value: number) => string
): string => {
  const then = `this time in ${previousName}`;
  if (previous === 0) return current === 0 ? "Nothing yet" : `Nothing by ${then}`;
  const difference = current - previous;
  if (Math.abs(difference) < 0.005) return `Same as ${then}`;
  const percent = Math.round((Math.abs(difference) / previous) * 100);
  const amount = format(Math.abs(difference));
  return `${amount} ${difference > 0 ? "more" : "less"} than ${then} (${percent}%)`;
};

export const sameDayLastMonth = (today: string): { start: string; end: string } => {
  const { start, end } = monthBounds(shiftMonth(today.slice(0, 7), -1));
  const day = Math.min(Number(today.slice(8, 10)), Number(end.slice(8, 10)));
  return { start, end: `${start.slice(0, 8)}${String(day).padStart(2, "0")}` };
};

export const sharePercent = (share: number): string =>
  share > 0 && share < 0.005 ? "<1%" : `${Math.round(share * 100)}%`;

export const chartScale = (months: MonthTotal[]): { peak: number; capped: boolean } => {
  const [top = 0, next = 0] = months
    .map((month) => Math.max(month.income, month.spending))
    .sort((a, b) => b - a);
  if (next > 0 && top > 3 * next) return { peak: 1.5 * next, capped: true };
  return { peak: Math.max(1, top), capped: false };
};

export const fromFirstActive = (months: MonthTotal[], minimum = 3): MonthTotal[] => {
  const first = months.findIndex((month) => month.income > 0 || month.spending > 0);
  if (first === -1) return months;
  return months.slice(Math.min(first, Math.max(0, months.length - minimum)));
};
