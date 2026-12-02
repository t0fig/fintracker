import { API } from "$app/env/private";
import { getRequestEvent } from "$app/server";
import { ApiError, parseApiError } from "#lib/utils/apiError.ts";
import { ACCOUNT_SCOPED } from "#lib/utils/accountScope.ts";

const TIMEOUT_MS = 30_000;

const send = (method: string, path: string, accessToken: string, body?: unknown) => {
  const headers: Record<string, string> = { Authorization: `Bearer ${accessToken}` };
  let payload: BodyInit | undefined;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  return fetch(API + path, {
    method,
    headers,
    body: payload,
    signal: AbortSignal.timeout(TIMEOUT_MS)
  });
};

const currentAccountId = async (accessToken: string): Promise<number> => {
  const res = await send("GET", "/user/current-account", accessToken);
  if (!res.ok) throw new ApiError(res.status, parseApiError(await res.text()));
  return (await res.json()).id;
};

const withAccount = async (path: string, accessToken: string) => {
  if (!ACCOUNT_SCOPED.test(path)) return path;
  const { locals } = getRequestEvent();
  locals.accountId ??= currentAccountId(accessToken);
  return `/accounts/${await locals.accountId}${path}`;
};

const request = async (method: string, path: string, accessToken: string, body?: unknown) =>
  send(method, await withAccount(path, accessToken), accessToken, body);

export const get = (path: string, accessToken: string) => request("GET", path, accessToken);

export const post = (path: string, body: unknown, accessToken: string) =>
  request("POST", path, accessToken, body);

export const put = (path: string, body: unknown, accessToken: string) =>
  request("PUT", path, accessToken, body);

export const remove = (path: string, accessToken: string) => request("DELETE", path, accessToken);
