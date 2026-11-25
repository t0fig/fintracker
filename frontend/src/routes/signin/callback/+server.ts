import { error, redirect } from "@sveltejs/kit";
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
    // An error page, not a redirect: redirecting to sign in again could loop.
    error(400, "Sign-in failed. Please try again.");
  }
  cookies.set(SESSION_COOKIE, session.id, cookieOptions(Math.floor(session.ttlMs / 1000)));
  redirect(303, "/");
};
