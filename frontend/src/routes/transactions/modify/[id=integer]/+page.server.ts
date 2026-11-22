import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { zfd } from "zod-form-data";
import { z } from "zod";

import "$lib/utils/requestHelpers";
import { getAccessToken } from "$lib/utils/requestHelpers";
import { parseApiError } from "$lib/utils/apiError";
import { toWireDate } from "$lib/utils/dates";

import type { Transaction } from "$lib/api";
import { getTransaction, modifyTransaction } from "$lib/utils/transactionRequests";
import { getTags } from "$lib/utils/tagRequests";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  try {
    return {
      transaction: await getTransaction(event.params.id, access_token),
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
  modify: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const schema = zfd.formData({
      name: zfd.text(
        z
          .string({ required_error: "Name is required!" })
          .min(1, { message: "Name must be at least 1 character long!" })
      ),
      amount: zfd.numeric(
        z
          .number({ required_error: "Amount is required!" })
          .min(0, { message: "Amount must be a positive number!" })
      )
    });
    const result = schema.safeParse(formData);
    if (!result.success) {
      const data = {
        data: Object.fromEntries(formData),
        errors: result.error.issues,
        errorFields: result.error.issues.map((i) => i.path[0])
      };
      return fail(400, data);
    }
    const transaction: Transaction = {
      name: result.data.name,
      amount: result.data.amount,
      date: toWireDate(formData.get("date")?.toString()),
      category: parseFloat(formData.get("category")?.toString() || "1"),
      tags: formData.getAll("tags").map((t) => t.toString()),
      description: formData.get("description")?.toString()
    };
    try {
      const res = await modifyTransaction(event.params.id, transaction, access_token);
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
    redirect(302, "/transactions");
  },
  go_back: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/transactions/");
  }
};
