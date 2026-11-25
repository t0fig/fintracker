import { redirect } from "@sveltejs/kit";
import type { AppSession } from "#lib/server/auth/oidc.ts";

/** Kept out of requestHelpers.ts, which imports $app/env/private, so it is unit-testable. */
export const getAccessToken = (session: AppSession | null) => {
  if (!session) redirect(302, "/");
  return session.accessToken;
};
