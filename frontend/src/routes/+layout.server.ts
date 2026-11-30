import type { LayoutServerLoad } from "./$types";
import type { Account } from "#lib/api.ts";
import { getAccounts, getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { readPrompt, type Prompt } from "#lib/utils/prompts.ts";
import { getAccessToken, safeReturnPath, tokenUsername } from "#lib/utils/session.ts";

export const load: LayoutServerLoad = async (event) => {
  const signedIn = event.locals.session !== null;
  let currentAccount: Account | undefined;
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
    try {
      [currentAccount, accounts, prompt] = await Promise.all([
        getCurrentAccount(accessToken),
        getAccounts(accessToken),
        readPrompt(params, accessToken)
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
    prompt,
    returnTo: safeReturnPath(event.url.searchParams.get("returnTo")),
    signInFailed: event.url.searchParams.get("signin") === "failed"
  };
};
