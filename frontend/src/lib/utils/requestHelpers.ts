import { env } from "$env/dynamic/private";
import { redirect } from "@sveltejs/kit";
import type { Session } from "@auth/sveltekit";

export let get = async (path: String, access_token: String) => {
  return await fetch(env.API + path, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export let post = async (path: String, body: Object, access_token: String) => {
  return await fetch(env.API + path, {
    method: "POST",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};
export let postFile = async (path: String, body: FormData, access_token: String) => {
  return await fetch(env.API + path, {
    method: "POST",
    body: body,
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export let put = async (path: String, body: Object, access_token: String) => {
  return await fetch(env.API + path, {
    method: "PUT",
    body: JSON.stringify(body),
    headers: {
      Authorization: `Bearer ${access_token}`,
      "Content-Type": "application/json"
    }
  });
};

export let remove = async (path: String, access_token: String) => {
  return await fetch(env.API + path, {
    method: "DELETE",
    headers: {
      Authorization: `Bearer ${access_token}`
    }
  });
};

export let getAccessToken = (session: Session | null) => {
  if (!session) redirect(302, "/");
  return session.access_token;
};
