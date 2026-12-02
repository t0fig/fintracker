import { redirect } from "@sveltejs/kit";
import type { PageServerLoad } from "./$types";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { loadOrFail } from "#lib/utils/actions.ts";
import { getAccessToken } from "#lib/utils/session.ts";

export const load: PageServerLoad = async (event) => {
  if (event.locals.session === null) return {};
  const account = await loadOrFail(() => getCurrentAccount(getAccessToken(event)));
  redirect(307, `/a/${account.id}${event.url.search}`);
};
