import { redirect } from "@sveltejs/kit";
import { clearOptions, getAuth, keycloakOrigin, SESSION_COOKIE } from "#lib/server/auth/index.ts";
import type { Actions } from "./$types";

export const actions = {
  // Redirects the browser to Keycloak's logout, so Keycloak sees its own
  // cookie and ends the SSO session, then returns to the landing page.
  default: async ({ cookies }) => {
    const logoutUrl = await getAuth().endSession(cookies.get(SESSION_COOKIE));
    cookies.delete(SESSION_COOKIE, clearOptions);
    redirect(303, logoutUrl ?? "/", { external: [keycloakOrigin()] });
  }
} satisfies Actions;
