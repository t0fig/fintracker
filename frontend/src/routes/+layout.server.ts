import type { LayoutServerLoad } from "./$types";
import { KEYCLOAK_REGISTRATION_ALLOWED } from "$app/env/private";
import type { Account } from "#lib/api.ts";
import { demoEnabled } from "#lib/server/auth/index.ts";
import { configuredPrivacyNotice } from "#lib/server/privacy.ts";
import { formatTimeLeft } from "#lib/utils/format.ts";
import { registrationOpen } from "#lib/utils/landing.ts";
import { getAccounts, getCurrentAccount, setTimeZone } from "#lib/utils/accountRequests.ts";
import { TIME_ZONE_COOKIE, TIME_ZONE_SYNCED_COOKIE } from "#lib/utils/period.ts";
import { readPrompt, type Prompt } from "#lib/utils/prompts.ts";
import { getAccessToken, safeReturnPath, tokenUsername } from "#lib/utils/session.ts";

export const load: LayoutServerLoad = async (event) => {
  const signedIn = event.locals.session !== null;
  const routeAccount = event.params.account ? Number(event.params.account) : undefined;
  let activeAccount: Account | undefined;
  let accounts: Account[] = [];
  let username: string | undefined;
  let prompt: Prompt | undefined;
  const params = new URLSearchParams({
    undo: event.url.searchParams.get("undo") ?? "",
    similar: event.url.searchParams.get("similar") ?? ""
  });
  if (signedIn) {
    const accessToken = getAccessToken(event);
    username = tokenUsername(accessToken);
    const zone = event.cookies.get(TIME_ZONE_COOKIE);
    try {
      if (zone && zone !== event.cookies.get(TIME_ZONE_SYNCED_COOKIE)) {
        const res = await setTimeZone(zone, accessToken);
        if (res.ok) {
          event.cookies.set(TIME_ZONE_SYNCED_COOKIE, zone, {
            path: "/",
            maxAge: 60 * 60 * 24 * 365,
            sameSite: "lax"
          });
        }
      }
      let current: Account | undefined;
      [accounts, current, prompt] = await Promise.all([
        getAccounts(accessToken),
        routeAccount ? undefined : getCurrentAccount(accessToken),
        routeAccount ? readPrompt(params, accessToken) : undefined
      ]);
      activeAccount =
        current ??
        accounts.find(({ id }) => id === routeAccount) ??
        (await getCurrentAccount(accessToken));
    } catch (error) {
      console.error("Loading the accounts failed:", error);
    }
  }
  return {
    signedIn,
    username,
    activeAccount,
    accounts,
    prompt,
    demoEnabled: demoEnabled(),
    privacyPage: configuredPrivacyNotice() !== null,
    registrationOpen: registrationOpen(KEYCLOAK_REGISTRATION_ALLOWED),
    demoTimeLeft:
      event.locals.session?.demoEndsAt === undefined
        ? undefined
        : formatTimeLeft(event.locals.session.demoEndsAt, Date.now()),
    demo: event.url.searchParams.get("demo"),
    returnTo: safeReturnPath(event.url.searchParams.get("returnTo")),
    signInFailed: event.url.searchParams.get("signin") === "failed"
  };
};
