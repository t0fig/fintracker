import { redirect } from "@sveltejs/kit";
import type { RequestHandler } from "./$types";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken } from "#lib/utils/session.ts";

export const GET: RequestHandler = async (event) => {
  const account = await getCurrentAccount(getAccessToken(event));
  redirect(303, `/accounts/${account.id}`);
};
