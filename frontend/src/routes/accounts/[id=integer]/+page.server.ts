import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { accountSchema } from "#lib/utils/schemas.ts";
import { getAccessToken, safeReturnPath } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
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
    redirect(303, backTo(event.url));
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const outcome = await submit(
      form,
      () => removeAccount(event.params.id, accessToken),
      "Account deleted."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, "/");
  }
} satisfies Actions;
