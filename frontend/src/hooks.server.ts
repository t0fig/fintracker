import type { Handle } from "@sveltejs/kit/hooks";
import { clearOptions, getAuth, SESSION_COOKIE } from "#lib/server/auth/index.ts";

export const handle: Handle = async ({ event, resolve }) => {
  const id = event.cookies.get(SESSION_COOKIE);
  event.locals.session = await getAuth().resolveSession(id);
  if (id && !event.locals.session) event.cookies.delete(SESSION_COOKIE, clearOptions);
  const response = await resolve(event);
  if (event.locals.session) response.headers.set("Cache-Control", "private, no-store");
  return response;
};
