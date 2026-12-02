import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { accountSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, formValues, invalid } from "#lib/utils/actions.ts";
import { parseApiError } from "#lib/utils/apiError.ts";
import { addAccount, switchAccount } from "#lib/utils/accountRequests.ts";

export const load: PageServerLoad = (event) => {
  getAccessToken(event);
  return {};
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = accountSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    let id: number;
    try {
      const created = await addAccount(result.data.name, result.data.currency, accessToken);
      if (!created.ok) {
        return fail(created.status >= 500 ? 502 : created.status, {
          data: formValues(form),
          errorMsg: parseApiError(await created.text())
        });
      }
      id = Number(await created.json());
      const switched = await switchAccount(id, accessToken);
      if (!switched.ok) throw new Error(`Switching failed with ${switched.status}`);
    } catch (cause) {
      return failed(form, cause);
    }
    redirect(303, `/a/${id}?saved=account-added`);
  }
} satisfies Actions;
