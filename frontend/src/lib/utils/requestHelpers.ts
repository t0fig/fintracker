import { env } from "$env/dynamic/private";
import { redirect } from "@sveltejs/kit";
import type { Session } from "@auth/sveltekit";

export const get = async (path: string, access_token: string) => {
  return await fetch(env.API + path, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export const post = async (path: string, body: unknown, access_token: string) => {
  return await fetch(env.API + path, {
    method: "POST",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};
export const postFile = async (path: string, body: FormData, access_token: string) => {
  return await fetch(env.API + path, {
    method: "POST",
    body: body,
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export const put = async (path: string, body: unknown, access_token: string) => {
  return await fetch(env.API + path, {
    method: "PUT",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};

export const remove = async (path: string, access_token: string) => {
  return await fetch(env.API + path, {
    method: "DELETE",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export const getAccessToken = (session: Session | null) => {
  if (!session) redirect(302, "/");
  return session.access_token;
};
