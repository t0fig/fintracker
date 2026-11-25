import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { modifyTransactionSchema } from "#lib/utils/schemas.ts";

import "#lib/utils/requestHelpers.ts";
import { getAccessToken } from "#lib/utils/requestHelpers.ts";
import { parseApiError } from "#lib/utils/apiError.ts";
import { buildTransaction } from "#lib/utils/builders.ts";

import type { Transaction } from "#lib/api.ts";
import { getTransaction, modifyTransaction } from "#lib/utils/transactionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";

export const load: PageServerLoad = async (event) => {
  const session = event.locals.session;
  const access_token = getAccessToken(session);
  try {
    return {
      transaction: await getTransaction(event.params.id, access_token),
      tags: await getTags(access_token)
    };
  } catch {
    return {
      errorMsg:
        "Unexpected error occurred while loading data. Please try again and refresh page if needed. You might need to logout and login again."
    };
  }
};

export const actions: Actions = {
  modify: async (event) => {
    const session = event.locals.session;
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const schema = modifyTransactionSchema;
    const result = schema.safeParse(formData);
    if (!result.success) {
      const data = {
        data: Object.fromEntries(formData),
        errors: result.error.issues,
        errorFields: result.error.issues.map((i) => i.path[0])
      };
      return fail(400, data);
    }
    const transaction: Transaction = buildTransaction(formData, result.data);
    try {
      const res = await modifyTransaction(event.params.id, transaction, access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: parseApiError(text) };
      }
    } catch {
      return {
        errorMsg:
          "Unexpected error occurred while adding account. Please try again and refresh page if needed."
      };
    }
    redirect(302, "/transactions");
  },
  go_back: async (event) => {
    const session = event.locals.session;
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/transactions/");
  }
};
