import { API } from "$app/env/private";

export const get = async (path: string, access_token: string) => {
  return await fetch(API + path, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export const post = async (path: string, body: unknown, access_token: string) => {
  return await fetch(API + path, {
    method: "POST",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};
export const postFile = async (path: string, body: FormData, access_token: string) => {
  return await fetch(API + path, {
    method: "POST",
    body,
    headers: { Authorization: `Bearer ${access_token}` }
  });
};

export const put = async (path: string, body: unknown, access_token: string) => {
  return await fetch(API + path, {
    method: "PUT",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};

export const remove = async (path: string, access_token: string) => {
  return await fetch(API + path, {
    method: "DELETE",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export { getAccessToken } from "./session";
