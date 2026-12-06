import { redirect } from "@sveltejs/kit";
import { clearOptions, getAuth, keycloakOrigin, SESSION_COOKIE } from "#lib/server/auth/index.ts";
import { endDemoSession } from "#lib/utils/demoRequests.ts";
import type { Actions, PageServerLoad } from "./$types";

export const load: PageServerLoad = () => redirect(303, "/");

export const actions = {
  default: async ({ cookies, locals }) => {
    if (locals.session?.demoEndsAt !== undefined) {
      await endDemoSession(locals.session.accessToken).catch((error: unknown) =>
        console.error("Ending the demo failed:", error)
      );
    }
    const logoutUrl = await getAuth().endSession(cookies.get(SESSION_COOKIE));
    cookies.delete(SESSION_COOKIE, clearOptions);
    redirect(303, logoutUrl ?? "/", { external: [keycloakOrigin()] });
  }
} satisfies Actions;
