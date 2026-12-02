import { describe, expect, it } from "vitest";
import { walkPages } from "#lib/utils/transactionPages.ts";

const fakeApi = (rows: number) => {
  const queries: string[] = [];
  const fetchPage = async (query: URLSearchParams) => {
    queries.push(String(query));
    const start = Number(query.get("after") ?? 0);
    const end = Math.min(start + Number(query.get("size")), rows);
    return {
      transactions: Array.from({ length: end - start }, (_, i) => start + i),
      total: rows,
      next: end < rows ? String(end) : null
    };
  };
  return { queries, fetchPage };
};

describe("walkPages", () => {
  it("follows the cursor page by page until the limit, asking only for the rows missing", async () => {
    const api = fakeApi(1200);

    const result = await walkPages(new URLSearchParams("q=rent"), 1100, api.fetchPage);

    expect(api.queries).toEqual([
      "q=rent&size=500",
      "q=rent&size=500&after=500",
      "q=rent&size=100&after=1000"
    ]);
    expect(result.transactions).toEqual(Array.from({ length: 1100 }, (_, i) => i));
    expect(result.total).toBe(1200);
  });

  it("stops when the API names no next page", async () => {
    const api = fakeApi(620);

    const result = await walkPages(new URLSearchParams(), 2000, api.fetchPage);

    expect(api.queries).toEqual(["size=500", "size=500&after=500"]);
    expect(result.transactions).toHaveLength(620);
    expect(result.total).toBe(620);
  });

  it("asks for a limit within one page in a single request", async () => {
    const api = fakeApi(80);

    const result = await walkPages(new URLSearchParams(), 50, api.fetchPage);

    expect(api.queries).toEqual(["size=50"]);
    expect(result.transactions).toHaveLength(50);
    expect(result.total).toBe(80);
  });
});
