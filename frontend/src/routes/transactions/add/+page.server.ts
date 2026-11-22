import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { addTransactionSchema } from "$lib/utils/schemas";

import "$lib/utils/requestHelpers";
import { getAccessToken } from "$lib/utils/requestHelpers";
import { parseApiError } from "$lib/utils/apiError";
import { buildTransaction } from "$lib/utils/builders";

import type { Transaction } from "$lib/api";
import { addTransaction } from "$lib/utils/transactionRequests";
import { getTags } from "$lib/utils/tagRequests";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  try {
    return {
      tags: await getTags(access_token)
    };
  } catch (e) {
    return {
      errorMsg:
        "Unexpected error occurred while loading data. Please try again and refresh page if needed. You might need to logout and login again."
    };
  }
};

export const actions: Actions = {
  add: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const schema = addTransactionSchema;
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
      const res = await addTransaction(transaction, access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: parseApiError(text) };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while adding account. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  go_back: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/transactions/");
  }
};
