import type { Category, FrequencyType, Repetition } from "#lib/api.ts";
import type { RepetitionDraft } from "#lib/utils/builders.ts";
import { formatDay } from "#lib/utils/format.ts";
import { UNIT_LABELS } from "#lib/utils/labels.ts";
import { shiftMonth } from "#lib/utils/period.ts";

export type RecurringSection = { name: "Upcoming" | "Ended"; repetitions: Repetition[] };

export const byNextDate = (repetitions: Repetition[]): RecurringSection[] => {
  const upcoming = repetitions
    .filter((repetition) => repetition.next_date)
    .sort(
      (a, b) =>
        (a.next_date ?? "").localeCompare(b.next_date ?? "") ||
        a.transaction.payee.localeCompare(b.transaction.payee)
    );
  const ended = repetitions
    .filter((repetition) => !repetition.next_date)
    .sort((a, b) => a.transaction.payee.localeCompare(b.transaction.payee));
  return [
    { name: "Upcoming" as const, repetitions: upcoming },
    { name: "Ended" as const, repetitions: ended }
  ].filter((section) => section.repetitions.length > 0);
};

const PER_MONTH: Record<FrequencyType, number> = {
  daily: 365 / 12,
  weekly: 52 / 12,
  monthly: 1,
  yearly: 1 / 12
};

export const monthlyTotals = (repetitions: Repetition[], categories: Category[]) => {
  const transfers = new Set(categories.filter((c) => c.kind === "transfer").map((c) => c.id));
  const totals = { income: 0, spending: 0 };
  for (const { next_date, frequency, transaction } of repetitions) {
    if (!next_date || !frequency.type || !frequency.value) continue;
    if (transaction.category_id !== null && transfers.has(transaction.category_id)) continue;
    const perMonth = (transaction.amount * PER_MONTH[frequency.type]) / frequency.value;
    if (transaction.type === "income") totals.income += perMonth;
    else totals.spending += perMonth;
  }
  return {
    income: Math.round(totals.income * 100) / 100,
    spending: Math.round(totals.spending * 100) / 100
  };
};

export const scheduleSentence = (draft: RepetitionDraft, today: string): string => {
  const { frequency, start_date: start, ending_condition: ending } = draft;
  if (!frequency?.type || !frequency.value || !start) return "";
  const on = (iso: string) => {
    const day = formatDay(iso, today);
    return day === "Today" || day === "Yesterday" ? day.toLowerCase() : day;
  };
  const unit = UNIT_LABELS[frequency.type];
  const parts = [
    frequency.value === 1 ? `every ${unit.slice(0, -1)}` : `every ${frequency.value} ${unit}`,
    `starting ${on(start)}`
  ];
  if (ending?.ending_type === "count" && ending.count) {
    parts.push(ending.count === 1 ? "once only" : `${ending.count} times`);
  } else if (ending?.ending_type === "date" && ending.ending_date) {
    parts.push(`until ${on(ending.ending_date)}`);
  } else if (ending?.ending_type === "never") {
    parts.push("with no end date");
  }
  const sentence = `${parts.join(", ")}.`;
  return sentence.charAt(0).toUpperCase() + sentence.slice(1);
};

export const nextMonthSameDay = (date: string): string => {
  const month = shiftMonth(date.slice(0, 7), 1);
  const [year, monthNumber] = month.split("-").map(Number);
  const lastDay = new Date(Date.UTC(year, monthNumber, 0)).getUTCDate();
  const day = Math.min(Number(date.slice(8, 10)), lastDay);
  return `${month}-${String(day).padStart(2, "0")}`;
};

const MAX_OCCURRENCES = 10000;

const occurrence = (start: string, type: FrequencyType, step: number): string => {
  const [year, month, day] = start.split("-").map(Number);
  if (type === "daily" || type === "weekly") {
    const days = type === "daily" ? step : step * 7;
    return new Date(Date.UTC(year, month - 1, day + days)).toISOString().slice(0, 10);
  }
  const months = type === "monthly" ? step : step * 12;
  const target = shiftMonth(start.slice(0, 7), months);
  const [targetYear, targetMonth] = target.split("-").map(Number);
  const lastDay = new Date(Date.UTC(targetYear, targetMonth, 0)).getUTCDate();
  return `${target}-${String(Math.min(day, lastDay)).padStart(2, "0")}`;
};

export const pastOccurrences = (draft: RepetitionDraft, today: string): string[] => {
  const { frequency, start_date: start, ending_condition: ending } = draft;
  if (!frequency?.type || !frequency.value || !start || start > today) return [];
  const dates: string[] = [];
  for (let index = 0; index < MAX_OCCURRENCES; index++) {
    const date = occurrence(start, frequency.type, index * frequency.value);
    if (date > today) break;
    if (ending?.ending_type === "date" && ending.ending_date && date > ending.ending_date) break;
    if (ending?.ending_type === "count" && ending.count && index >= ending.count) break;
    dates.push(date);
  }
  return dates;
};

export const backfillNote = (draft: RepetitionDraft, today: string): string => {
  const dates = pastOccurrences(draft, today);
  if (dates.length === 0 || (dates.length === 1 && dates[0] === today)) return "";
  const range =
    dates.length === 1
      ? formatDay(dates[0], today)
      : `${formatDay(dates[0], today)} to ${formatDay(dates[dates.length - 1], today)}`;
  const count = dates.length === 1 ? "1 transaction" : `${dates.length} transactions`;
  return `Adding it records ${count} now, ${range}. Any already recorded with the same name, amount and date are skipped.`;
};
