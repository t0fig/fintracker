import { redirect } from "@sveltejs/kit";
import {
  cookieOptions,
  getAuth,
  keycloakOrigin,
  SIGNIN_COOKIE,
  SIGNIN_TTL_SECONDS
} from "#lib/server/auth/index.ts";
import type { Actions, PageServerLoad } from "./$types";

export const load: PageServerLoad = () => redirect(303, "/");

export const actions = {
  default: async ({ cookies }) => {
    const { url, state } = await getAuth().beginSignIn();
    cookies.set(SIGNIN_COOKIE, state, cookieOptions(SIGNIN_TTL_SECONDS));
    redirect(303, url, { external: [keycloakOrigin()] });
  }
} satisfies Actions;
