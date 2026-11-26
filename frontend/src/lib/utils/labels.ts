import type { Category, FrequencyType, Repetition } from "#lib/api.ts";
import { formatDate } from "#lib/utils/dates.ts";

export const CATEGORY_LABELS: Record<Category, string> = { 0: "Income", 1: "Expense" };

export const UNIT_LABELS: Record<FrequencyType, string> = {
  daily: "days",
  weekly: "weeks",
  monthly: "months",
  yearly: "years"
};

export const signedAmount = (category: Category, amount: number): string =>
  `${category === 0 ? "+" : "-"}${amount.toFixed(2)}`;

export const repeatsLabel = ({ type, value }: Repetition["frequency"]): string => {
  if (!type) return "";
  const unit = UNIT_LABELS[type];
  return value === 1 ? `Every ${unit.slice(0, -1)}` : `Every ${value} ${unit}`;
};

export const endsLabel = (end: Repetition["ending_condition"]): string => {
  switch (end.ending_type) {
    case "count":
      return end.count === 1 ? "After 1 time" : `After ${end.count} times`;
    case "date":
      return `On ${formatDate(end.ending_date)}`;
    default:
      return "Never";
  }
};
