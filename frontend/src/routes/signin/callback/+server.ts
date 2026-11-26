import { redirect } from "@sveltejs/kit";
import {
  clearOptions,
  cookieOptions,
  describeError,
  getAuth,
  SESSION_COOKIE,
  SIGNIN_COOKIE
} from "#lib/server/auth/index.ts";
import type { RequestHandler } from "./$types";

export const GET: RequestHandler = async ({ url, cookies }) => {
  const state = cookies.get(SIGNIN_COOKIE);
  cookies.delete(SIGNIN_COOKIE, clearOptions);
  let session;
  try {
    session = await getAuth().completeSignIn(url, state);
  } catch (cause) {
    console.error("Sign-in failed:", describeError(cause));
    redirect(303, "/?signin=failed");
  }
  cookies.set(SESSION_COOKIE, session.id, cookieOptions());
  redirect(303, session.returnTo);
};
