import { get, post, postFile, put, remove } from "$lib/utils/requestHelpers";
import type { Transaction } from "$lib/api";

export let getTransactions = async (
  query: String,
  access_token: String
): Promise<Transaction[]> => {
  return await get("/transactions?" + query, access_token).then((res) => res.json());
};

export let getTransaction = async (id: String, access_token: String): Promise<Transaction> => {
  return await get(`/transactions/${id}`, access_token).then((res) => res.json());
};

export let getSpending = async (access_token: String): Promise<Number> => {
  return Number(await get("/transactions/spending", access_token).then((res) => res.text()));
};

export let getIncome = async (access_token: String): Promise<Number> => {
  return Number(await get("/transactions/income", access_token).then((res) => res.text()));
};

export let getBalance = async (access_token: String): Promise<Number> => {
  return Number(await get("/transactions/balance", access_token).then((res) => res.text()));
};

export let addTransaction = async (transaction: Transaction, access_token: String) => {
  return await post(`/transactions`, transaction, access_token);
};

export let modifyTransaction = async (
  id: String,
  transaction: Transaction,
  access_token: String
) => {
  return await put(`/transactions/${id}`, transaction, access_token);
};

export let removeTransaction = async (id: String, access_token: String) => {
  return await remove(`/transactions/${id}`, access_token);
};

export let getPdfReport = async (query: String, access_token: String) => {
  return await get("/report?" + query, access_token);
};

export let getCsv = async (query: String, access_token: String) => {
  return await get("/csv?" + query, access_token);
};

export let importCsv = async (query: String, body: FormData, access_token: String) => {
  return await postFile("/csv?" + query, body, access_token);
};
