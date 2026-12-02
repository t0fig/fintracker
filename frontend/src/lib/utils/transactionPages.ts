import { API_PAGE } from "#lib/utils/filters.ts";

export type Page<T> = { transactions: T[]; total: number; next: string | null };

export const walkPages = async <T>(
  query: URLSearchParams,
  limit: number,
  fetchPage: (query: URLSearchParams) => Promise<Page<T>>
) => {
  const request = (size: number, after?: string) => {
    const pageQuery = new URLSearchParams(query);
    pageQuery.set("size", String(Math.min(API_PAGE, size)));
    if (after) pageQuery.set("after", after);
    return fetchPage(pageQuery);
  };
  const first = await request(limit);
  const transactions = [...first.transactions];
  let next = first.next;
  while (next && transactions.length < limit) {
    const page = await request(limit - transactions.length, next);
    transactions.push(...page.transactions);
    next = page.next;
  }
  return { transactions, total: first.total };
};
