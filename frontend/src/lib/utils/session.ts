import { redirect } from "@sveltejs/kit";
import type { Session } from "@auth/sveltekit";

/**
 * The only auth guard on protected routes: redirects to the landing page when
 * there is no session. Kept apart from requestHelpers.ts, which reads
 * $env/dynamic/private, so it can be tested without SvelteKit.
 */
export const getAccessToken = (session: Session | null) => {
  if (!session) redirect(302, "/");
  return session.access_token;
};
