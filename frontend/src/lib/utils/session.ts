import { redirect } from "@sveltejs/kit";
import type { AppSession } from "#lib/server/auth/oidc.ts";

interface GuardedEvent {
  locals: { session: AppSession | null };
  url: URL;
}

export const safeReturnPath = (value: unknown): string | undefined =>
  typeof value === "string" &&
  value.startsWith("/") &&
  !value.startsWith("//") &&
  !value.startsWith("/\\")
    ? value
    : undefined;

export const getAccessToken = (event: GuardedEvent) => {
  const session = event.locals.session;
  if (!session) {
    const returnTo = event.url.pathname + event.url.search;
    redirect(302, `/?returnTo=${encodeURIComponent(returnTo)}`);
  }
  return session.accessToken;
};
