import { error, redirect } from "@sveltejs/kit";
import {
  brokerToken,
  cookieOptions,
  demoEnabled,
  demoPassword,
  getAuth,
  SESSION_COOKIE
} from "#lib/server/auth/index.ts";
import {
  claimSeat,
  endDemoSession,
  releaseSeat,
  startDemoSession
} from "#lib/utils/demoRequests.ts";
import { startDemo } from "#lib/utils/demoStart.ts";
import { TIME_ZONE_COOKIE, TIME_ZONE_SYNCED_COOKIE } from "#lib/utils/period.ts";
import type { Actions, PageServerLoad } from "./$types";

export const load: PageServerLoad = () => redirect(303, "/");

export const actions = {
  default: async ({ cookies, locals }) => {
    if (!demoEnabled()) error(404, "Not found");
    if (locals.session) redirect(303, "/");
    const zone = cookies.get(TIME_ZONE_COOKIE) || "UTC";
    const auth = getAuth();
    const result = await startDemo({
      claim: async () => claimSeat(await brokerToken()),
      release: async (username) => releaseSeat(username, await brokerToken()),
      signIn: (lease) =>
        auth.startDemo(lease.username, demoPassword(), Date.parse(lease.expires_at)),
      prepare: (accessToken) => startDemoSession(zone, accessToken),
      abandon: async ({ id, accessToken }) => {
        await endDemoSession(accessToken).catch(() => undefined);
        await auth.endSession(id);
      }
    });
    if ("failed" in result) redirect(303, `/?demo=${result.failed}`);
    cookies.set(SESSION_COOKIE, result.session, cookieOptions());
    cookies.set(TIME_ZONE_SYNCED_COOKIE, zone, {
      path: "/",
      maxAge: 60 * 60 * 24 * 365,
      sameSite: "lax"
    });
    redirect(303, "/");
  }
} satisfies Actions;
