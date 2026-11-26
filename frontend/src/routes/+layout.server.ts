import type { LayoutServerLoad } from "./$types";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken } from "#lib/utils/requestHelpers.ts";

// Never return the session: layout data is serialized into every page.
export const load: LayoutServerLoad = async (event) => {
  const session = event.locals.session;
  let currentAccount;
  if (session) {
    currentAccount = await getCurrentAccount(getAccessToken(session));
  }
  return {
    signedIn: session !== null,
    currentAccount: currentAccount,
    signInFailed: event.url.searchParams.get("signin") === "failed"
  };
};
