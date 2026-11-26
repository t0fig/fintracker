import { redirect } from "@sveltejs/kit";
import { clearOptions, getAuth, keycloakOrigin, SESSION_COOKIE } from "#lib/server/auth/index.ts";
import type { Actions, PageServerLoad } from "./$types";

export const load: PageServerLoad = () => redirect(303, "/");

export const actions = {
  default: async ({ cookies }) => {
    const logoutUrl = await getAuth().endSession(cookies.get(SESSION_COOKIE));
    cookies.delete(SESSION_COOKIE, clearOptions);
    redirect(303, logoutUrl ?? "/", { external: [keycloakOrigin()] });
  }
} satisfies Actions;
