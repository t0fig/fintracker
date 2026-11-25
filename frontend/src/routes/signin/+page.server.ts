import { redirect } from "@sveltejs/kit";
import { cookieOptions, getAuth, SIGNIN_COOKIE, SIGNIN_TTL_SECONDS } from "$lib/server/auth";
import type { Actions } from "./$types";

export const actions = {
  default: async ({ cookies }) => {
    const { url, state } = await getAuth().beginSignIn();
    cookies.set(SIGNIN_COOKIE, state, cookieOptions(SIGNIN_TTL_SECONDS));
    redirect(303, url);
  }
} satisfies Actions;
