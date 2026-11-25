import { get, post, postFile, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Transaction } from "#lib/api.ts";

export const getTransactions = async (
  query: string,
  access_token: string
): Promise<Transaction[]> => {
  return await get("/transactions?" + query, access_token).then((res) => res.json());
};

export const getTransaction = async (id: string, access_token: string): Promise<Transaction> => {
  const res = await get(`/transactions/${id}`, access_token);
  if (!res.ok) throw new Error(`Transaction ${id} could not be loaded: ${res.status}`);
  return res.json();
};

export const getSpending = async (access_token: string): Promise<number> => {
  return Number(await get("/transactions/spending", access_token).then((res) => res.text()));
};

export const getIncome = async (access_token: string): Promise<number> => {
  return Number(await get("/transactions/income", access_token).then((res) => res.text()));
};

export const getBalance = async (access_token: string): Promise<number> => {
  return Number(await get("/transactions/balance", access_token).then((res) => res.text()));
};

export const addTransaction = async (transaction: Transaction, access_token: string) => {
  return await post(`/transactions`, transaction, access_token);
};

export const modifyTransaction = async (
  id: string,
  transaction: Transaction,
  access_token: string
) => {
  return await put(`/transactions/${id}`, transaction, access_token);
};

export const removeTransaction = async (id: string, access_token: string) => {
  return await remove(`/transactions/${id}`, access_token);
};

export const getPdfReport = async (query: string, access_token: string) => {
  return await get("/report?" + query, access_token);
};

export const getCsv = async (query: string, access_token: string) => {
  return await get("/csv?" + query, access_token);
};

export const importCsv = async (query: string, body: FormData, access_token: string) => {
  return await postFile("/csv?" + query, body, access_token);
};
