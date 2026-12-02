import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type {
  CategoryTotal,
  Dashboard,
  MonthTotal,
  Payee,
  Transaction,
  TransactionRequest
} from "#lib/api.ts";

export const getTransactions = async (query: URLSearchParams, accessToken: string) => {
  const res = await get("/transactions?" + query, accessToken);
  const transactions = await readJson<Transaction[]>(res);
  return {
    transactions,
    total: Number(res.headers.get("x-total-count") ?? transactions.length),
    next: res.headers.get("x-next-cursor")
  };
};

export const getTransaction = async (id: string, accessToken: string): Promise<Transaction> =>
  readJson(await get(`/transactions/${id}`, accessToken));

export const getSpending = async (accessToken: string, query = new URLSearchParams()) =>
  readJson<number>(await get(`/transactions/spending?${query}`, accessToken));

export const getIncome = async (accessToken: string, query = new URLSearchParams()) =>
  readJson<number>(await get(`/transactions/income?${query}`, accessToken));

export const getBalance = async (accessToken: string): Promise<number> =>
  readJson(await get("/transactions/balance", accessToken));

export const getSpendingByCategory = async (
  query: URLSearchParams,
  accessToken: string
): Promise<CategoryTotal[]> =>
  readJson(await get(`/transactions/spending-by-category?${query}`, accessToken));

export const getMonthlyTotals = async (
  months: number,
  accessToken: string
): Promise<MonthTotal[]> =>
  readJson(await get(`/transactions/monthly-totals?months=${months}`, accessToken));

export const addTransaction = (transaction: TransactionRequest, accessToken: string) =>
  post("/transactions", transaction, accessToken);

export const modifyTransaction = (
  id: string,
  transaction: TransactionRequest,
  accessToken: string
) => put(`/transactions/${id}`, transaction, accessToken);

export const removeTransaction = (id: string, accessToken: string) =>
  remove(`/transactions/${id}`, accessToken);

export const categoriseTransactions = (
  ids: number[],
  categoryId: number | null,
  accessToken: string
) => post("/transactions/categorise", { ids, category_id: categoryId }, accessToken);

const CATEGORISE_BATCH = 500;

export const categoriseInBatches = async (
  ids: number[],
  categoryId: number | null,
  accessToken: string
): Promise<Response> => {
  let res: Response | undefined;
  for (let start = 0; start < ids.length; start += CATEGORISE_BATCH) {
    res = await categoriseTransactions(
      ids.slice(start, start + CATEGORISE_BATCH),
      categoryId,
      accessToken
    );
    if (!res.ok) return res;
  }
  return res ?? new Response(null, { status: 204 });
};

export const getPayees = async (accessToken: string): Promise<Payee[]> =>
  readJson(await get("/transactions/payees", accessToken));

export const getDashboard = async (
  query: URLSearchParams,
  accessToken: string
): Promise<Dashboard> => readJson(await get(`/dashboard?${query}`, accessToken));

export const getPdfReport = (query: URLSearchParams, accessToken: string) =>
  get("/report?" + query, accessToken);

export const exportCsv = (request: object, accessToken: string) =>
  post("/csv/export", request, accessToken);

export const importCsv = (query: URLSearchParams, body: FormData, accessToken: string) =>
  post("/csv?" + query, body, accessToken);
