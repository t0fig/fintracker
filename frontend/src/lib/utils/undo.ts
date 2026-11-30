import type { TransactionRequest } from "#lib/api.ts";

export type Undoable = Required<Pick<TransactionRequest, "payee" | "amount" | "type" | "date">> &
  Pick<TransactionRequest, "category_id" | "memo" | "tags">;

export const encodeUndo = (transaction: Undoable): string =>
  Buffer.from(
    JSON.stringify({
      payee: transaction.payee,
      amount: transaction.amount,
      type: transaction.type,
      date: transaction.date,
      category_id: transaction.category_id ?? null,
      memo: transaction.memo ?? "",
      tags: transaction.tags ?? []
    })
  ).toString("base64url");

export const decodeUndo = (token: string | null): Undoable | undefined => {
  if (!token || token.length > 4000) return undefined;
  try {
    const value = JSON.parse(Buffer.from(token, "base64url").toString("utf8"));
    const valid =
      typeof value.payee === "string" &&
      typeof value.amount === "number" &&
      (value.type === "income" || value.type === "expense") &&
      typeof value.date === "string" &&
      /^\d{4}-\d{2}-\d{2}$/.test(value.date) &&
      (value.category_id === null || Number.isInteger(value.category_id)) &&
      typeof value.memo === "string" &&
      Array.isArray(value.tags) &&
      value.tags.every((tag: unknown) => typeof tag === "string");
    return valid ? value : undefined;
  } catch {
    return undefined;
  }
};
