import { get, post, put, remove } from "$lib/utils/requestHelpers";
import type { Account } from "$lib/api";

export let getAccounts = async (access_token: String): Promise<Account[]> => {
  return await get("/accounts", access_token).then((res) => res.json());
};
export let getCurrentAccount = async (access_token: String): Promise<Account> => {
  return await get("/user/current-account", access_token).then((res) => res.json());
};
export let addAccount = async (name: String, access_token: String) => {
  return await post("/accounts", { name: name.toUpperCase() }, access_token);
};
export let renameAccount = async (id: Number, name: String, access_token: String) => {
  return await put(`/accounts/${id}`, { name: name.toUpperCase() }, access_token);
};
export let switchAccount = async (id: String, access_token: String) => {
  return await put("/user/current-account", { id: id }, access_token);
};
export let removeAccount = async (id: String, access_token: String) => {
  return await remove(`/accounts/${id}`, access_token);
};
