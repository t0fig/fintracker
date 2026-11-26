import { redirect } from "@sveltejs/kit";
import {
  cookieOptions,
  getAuth,
  keycloakOrigin,
  SIGNIN_COOKIE,
  SIGNIN_TTL_SECONDS
} from "#lib/server/auth/index.ts";
import { safeReturnPath } from "#lib/utils/session.ts";
import type { Actions, PageServerLoad } from "./$types";

export const load: PageServerLoad = () => redirect(303, "/");

export const actions = {
  default: async ({ cookies, request }) => {
    const returnTo = safeReturnPath((await request.formData()).get("returnTo")) ?? "/";
    const { url, state } = await getAuth().beginSignIn(returnTo);
    cookies.set(SIGNIN_COOKIE, state, cookieOptions(SIGNIN_TTL_SECONDS));
    redirect(303, url, { external: [keycloakOrigin()] });
  }
} satisfies Actions;
