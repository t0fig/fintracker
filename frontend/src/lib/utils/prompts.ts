import { getCategories } from "#lib/utils/categoryRequests.ts";
import { readId } from "#lib/utils/filters.ts";
import { getTransaction, getTransactions } from "#lib/utils/transactionRequests.ts";
import { decodeUndo } from "#lib/utils/undo.ts";

export type Prompt =
  | { kind: "similar"; id: number; payee: string; category: string; count: number }
  | { kind: "undo"; token: string; payee: string };

export const uncategorisedLike = (payee: string, type: string, size: number) =>
  new URLSearchParams({ payee, type, category_id: "none", size: String(size) });

const similarPrompt = async (id: number, accessToken: string): Promise<Prompt | undefined> => {
  try {
    const [transaction, categories] = await Promise.all([
      getTransaction(String(id), accessToken),
      getCategories(accessToken)
    ]);
    const category = categories.find((c) => c.id === transaction.category_id);
    if (!category) return undefined;
    const { total } = await getTransactions(
      uncategorisedLike(transaction.payee, transaction.type, 1),
      accessToken
    );
    return total > 0
      ? { kind: "similar", id, payee: transaction.payee, category: category.name, count: total }
      : undefined;
  } catch {
    return undefined;
  }
};

export const readPrompt = async (
  params: URLSearchParams,
  accessToken: string
): Promise<Prompt | undefined> => {
  const token = params.get("undo");
  const undone = decodeUndo(token);
  if (token && undone) return { kind: "undo", token, payee: undone.payee };
  const similar = readId(params.get("similar"));
  return similar ? similarPrompt(similar, accessToken) : undefined;
};
