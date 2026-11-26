import type { LayoutServerLoad } from "./$types";
import type { Account } from "#lib/api.ts";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken, safeReturnPath } from "#lib/utils/session.ts";

// Never return the session: layout data is serialized into every page.
export const load: LayoutServerLoad = async (event) => {
  const signedIn = event.locals.session !== null;
  let currentAccount: Account | undefined;
  if (signedIn) {
    try {
      currentAccount = await getCurrentAccount(getAccessToken(event));
    } catch (error) {
      console.error("Loading the current account failed:", error);
    }
  }
  return {
    signedIn,
    currentAccount,
    returnTo: safeReturnPath(event.url.searchParams.get("returnTo")),
    signInFailed: event.url.searchParams.get("signin") === "failed"
  };
};
