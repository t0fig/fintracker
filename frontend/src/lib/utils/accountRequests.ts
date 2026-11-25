import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Account } from "#lib/api.ts";

export const getAccounts = async (access_token: string): Promise<Account[]> => {
  return await get("/accounts", access_token).then((res) => res.json());
};
export const getCurrentAccount = async (access_token: string): Promise<Account> => {
  return await get("/user/current-account", access_token).then((res) => res.json());
};
export const addAccount = async (name: string, access_token: string) => {
  return await post("/accounts", { name: name.toUpperCase() }, access_token);
};
export const renameAccount = async (id: number, name: string, access_token: string) => {
  return await put(`/accounts/${id}`, { name: name.toUpperCase() }, access_token);
};
export const switchAccount = async (id: string, access_token: string) => {
  return await put("/user/current-account", { id: id }, access_token);
};
export const removeAccount = async (id: string, access_token: string) => {
  return await remove(`/accounts/${id}`, access_token);
};
