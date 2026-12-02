import { readJson } from "#lib/utils/apiError.ts";
import { get, post, put, remove } from "#lib/utils/requestHelpers.ts";
import type { Account } from "#lib/api.ts";

export const getAccounts = async (accessToken: string): Promise<Account[]> =>
  readJson(await get("/accounts", accessToken));

export const getAccount = async (id: string, accessToken: string): Promise<Account> =>
  readJson(await get(`/accounts/${id}`, accessToken));

export const getCurrentAccount = async (accessToken: string): Promise<Account> =>
  readJson(await get("/user/current-account", accessToken));

export const addAccount = (name: string, currency: string | undefined, accessToken: string) =>
  post("/accounts", { name, currency }, accessToken);

export const renameAccount = (
  id: number,
  name: string,
  currency: string | undefined,
  accessToken: string
) => put(`/accounts/${id}`, { name, currency }, accessToken);

export const switchAccount = (id: number, accessToken: string) =>
  put("/user/current-account", { id }, accessToken);

export const setTimeZone = (timeZone: string, accessToken: string) =>
  put("/user/time-zone", { time_zone: timeZone }, accessToken);

export const removeAccount = (id: string, accessToken: string) =>
  remove(`/accounts/${id}`, accessToken);
