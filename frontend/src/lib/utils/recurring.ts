import type { Repetition } from "#lib/api.ts";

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
