import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Transaction } from "#lib/api.ts";

export const getTransactions = async (query: string, accessToken: string): Promise<Transaction[]> =>
  readJson(await get("/transactions?" + query, accessToken));

export const getTransaction = async (id: string, accessToken: string): Promise<Transaction> =>
  readJson(await get(`/transactions/${id}`, accessToken));

export const getSpending = async (accessToken: string): Promise<number> =>
  readJson(await get("/transactions/spending", accessToken));

export const getIncome = async (accessToken: string): Promise<number> =>
  readJson(await get("/transactions/income", accessToken));

export const getBalance = async (accessToken: string): Promise<number> =>
  readJson(await get("/transactions/balance", accessToken));

export const addTransaction = (transaction: Transaction, accessToken: string) =>
  post("/transactions", transaction, accessToken);

export const modifyTransaction = (id: string, transaction: Transaction, accessToken: string) =>
  put(`/transactions/${id}`, transaction, accessToken);

export const removeTransaction = (id: string, accessToken: string) =>
  remove(`/transactions/${id}`, accessToken);

export const getPdfReport = (query: string, accessToken: string) =>
  get("/report?" + query, accessToken);

export const getCsv = (query: string, accessToken: string) => get("/csv?" + query, accessToken);

export const importCsv = (query: string, body: FormData, accessToken: string) =>
  post("/csv?" + query, body, accessToken);
