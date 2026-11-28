import type { LayoutServerLoad } from "./$types";
import type { Account } from "#lib/api.ts";
import { getAccounts, getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken, safeReturnPath, tokenUsername } from "#lib/utils/session.ts";

export const load: LayoutServerLoad = async (event) => {
  const signedIn = event.locals.session !== null;
  let currentAccount: Account | undefined;
  let accounts: Account[] = [];
  let username: string | undefined;
  if (signedIn) {
    const accessToken = getAccessToken(event);
    username = tokenUsername(accessToken);
    try {
      [currentAccount, accounts] = await Promise.all([
        getCurrentAccount(accessToken),
        getAccounts(accessToken)
      ]);
    } catch (error) {
      console.error("Loading the accounts failed:", error);
    }
  }
  return {
    signedIn,
    username,
    currentAccount,
    accounts,
    returnTo: safeReturnPath(event.url.searchParams.get("returnTo")),
    signInFailed: event.url.searchParams.get("signin") === "failed"
  };
};
