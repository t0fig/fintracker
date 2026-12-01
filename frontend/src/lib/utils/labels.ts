import type { CategoryKind, FrequencyType, Repetition, TransactionType } from "#lib/api.ts";
import { formatDate } from "#lib/utils/dates.ts";

export const TYPE_LABELS: Record<TransactionType, string> = {
  income: "Income",
  expense: "Spending"
};

export const KIND_LABELS: Record<CategoryKind, string> = {
  ...TYPE_LABELS,
  transfer: "Transfer"
};

export const UNIT_LABELS: Record<FrequencyType, string> = {
  daily: "days",
  weekly: "weeks",
  monthly: "months",
  yearly: "years"
};

export const repeatsLabel = ({ type, value }: Repetition["frequency"]): string => {
  if (!type) return "";
  const unit = UNIT_LABELS[type];
  return value === 1 ? `Every ${unit.slice(0, -1)}` : `Every ${value} ${unit}`;
};

export const endsPhrase = (end: Partial<Repetition["ending_condition"]>): string => {
  switch (end.ending_type) {
    case "count":
      return end.count === 1 ? "ends after 1 time" : `ends after ${end.count} times`;
    case "date":
      return `ends ${formatDate(end.ending_date ?? undefined)}`;
    default:
      return "";
  }
};
