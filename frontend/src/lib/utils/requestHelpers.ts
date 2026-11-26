import { API } from "$app/env/private";

const TIMEOUT_MS = 30_000;

const request = (method: string, path: string, accessToken: string, body?: unknown) => {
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

export const get = (path: string, accessToken: string) => request("GET", path, accessToken);

export const post = (path: string, body: unknown, accessToken: string) =>
  request("POST", path, accessToken, body);

export const put = (path: string, body: unknown, accessToken: string) =>
  request("PUT", path, accessToken, body);

export const remove = (path: string, accessToken: string) => request("DELETE", path, accessToken);
