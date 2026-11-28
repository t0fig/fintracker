import type { Transaction } from "#lib/api.ts";

export type Day = { date: string; total: number; transactions: Transaction[] };

const signed = (transaction: Transaction) =>
  transaction.type === "income" ? transaction.amount : -transaction.amount;

const cents = (value: number) => Math.round(value * 100);

export const groupByDay = (transactions: Transaction[]): Day[] => {
  const days: Day[] = [];
  for (const transaction of transactions) {
    const last = days.at(-1);
    if (last?.date === transaction.date) {
      last.transactions.push(transaction);
      last.total = (cents(last.total) + cents(signed(transaction))) / 100;
    } else {
      days.push({
        date: transaction.date,
        total: signed(transaction),
        transactions: [transaction]
      });
    }
  }
  return days;
};
