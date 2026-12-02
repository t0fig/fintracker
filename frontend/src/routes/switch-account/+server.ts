import { redirect } from "@sveltejs/kit";
import type { RequestHandler } from "./$types";
import { switchAccount } from "#lib/utils/accountRequests.ts";
import { switchedPath } from "#lib/utils/accountPaths.ts";
import { getAccessToken, safeReturnPath } from "#lib/utils/session.ts";

export const POST: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const form = await event.request.formData();
  const returnTo = safeReturnPath(form.get("returnTo"));
  const id = Number(form.get("id"));
  const res = await switchAccount(id, accessToken);
  if (!res.ok) {
    console.error("Switching account failed with status", res.status);
    redirect(303, returnTo ?? "/");
  }
  redirect(303, switchedPath(returnTo, id));
};
