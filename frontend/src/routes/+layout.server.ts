import type { LayoutServerLoad } from "./$types";
import { getCurrentAccount } from "$lib/utils/accountRequests";
import { getAccessToken } from "$lib/utils/requestHelpers";

export const load: LayoutServerLoad = async (event) => {
  const session = await event.locals.auth();
  let currentAccount;
  if (session) {
    currentAccount = await getCurrentAccount(getAccessToken(session));
  }
  return {
    session: session,
    currentAccount: currentAccount
  };
};
