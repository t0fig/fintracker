import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { accountSchema } from "#lib/utils/schemas.ts";
import { getAccessToken, safeReturnPath } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit, unconfirmed } from "#lib/utils/actions.ts";
import { accountOf } from "#lib/utils/accountPaths.ts";
import { withParams } from "#lib/utils/flash.ts";
import { getAccount, removeAccount, renameAccount } from "#lib/utils/accountRequests.ts";

const backTo = (url: URL) => safeReturnPath(url.searchParams.get("from")) ?? "/";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const account = await loadOrFail(() => getAccount(event.params.id, accessToken));
  return { account, from: backTo(event.url) };
};

export const actions = {
  save: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = accountSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () =>
        renameAccount(Number(event.params.id), result.data.name, result.data.currency, accessToken),
      "Account saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, withParams(backTo(event.url), { saved: "account-modified" }, "/"));
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const unasked = unconfirmed(form);
    if (unasked) return unasked;
    const outcome = await submit(
      form,
      () => removeAccount(event.params.id, accessToken),
      "Account deleted."
    );
    if (isActionFailure(outcome)) return outcome;
    const back = backTo(event.url);
    const gone = accountOf(back) === Number(event.params.id);
    redirect(303, withParams(gone ? "/" : back, { saved: "account-deleted" }, "/"));
  }
} satisfies Actions;
