import { error, redirect } from "@sveltejs/kit";
import type { RequestHandler } from "./$types";
import { movedPath } from "#lib/utils/accountPaths.ts";
import { getCurrentAccount } from "#lib/utils/accountRequests.ts";
import { getAccessToken } from "#lib/utils/session.ts";

export const GET: RequestHandler = async (event) => {
  const account = await getCurrentAccount(getAccessToken(event));
  const target = movedPath(`/${event.params.old}`, event.url.search, account.id);
  if (!target) error(404);
  redirect(307, target);
};
