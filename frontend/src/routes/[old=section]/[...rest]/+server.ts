import { redirect } from "@sveltejs/kit";
import type { RequestHandler } from "./$types";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken } from "#lib/utils/session.ts";

export const GET: RequestHandler = async (event) => {
  const account = await getCurrentAccount(getAccessToken(event));
  const { old, rest } = event.params;
  redirect(307, `/a/${account.id}/${old}${rest ? `/${rest}` : ""}${event.url.search}`);
};
