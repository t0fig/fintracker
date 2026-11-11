import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { zfd } from "zod-form-data";
import { z } from "zod";

import "$lib/utils/requestHelpers";
import { getAccessToken } from "$lib/utils/requestHelpers";
import {
  addAccount,
  getAccounts,
  getCurrentAccount,
  removeAccount,
  renameAccount,
  switchAccount
} from "$lib/utils/accountRequests";
import { getBalance, getIncome, getSpending } from "$lib/utils/transactionRequests";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  try {
    return {
      accounts: await getAccounts(access_token),
      current: await getCurrentAccount(access_token),
      income: await getIncome(access_token),
      expense: await getSpending(access_token),
      balance: await getBalance(access_token)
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
    const schema = zfd.formData({
      name: zfd.text(
        z
          .string({ required_error: "Name is required!" })
          .min(1, { message: "Name must be at least 1 character long!" })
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
    try {
      const res = await addAccount(result.data.name, access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: text.split(",")[1].split(":")[1].replace(/"/g, "") };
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
  switch: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const id = formData.get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    try {
      const res = await switchAccount(id.toString(), access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: text.split(",")[1].split(":")[1].replace(/"/g, "") };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  rename: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const schema = zfd.formData({
      id: zfd.numeric(
        z
          .number({ required_error: "Id is required!" })
          .min(1, { message: "Id must be a positive integer!" })
      ),
      name: zfd.text(
        z
          .string({ required_error: "Name is required!" })
          .min(1, { message: "Name must be at least 1 character long!" })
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
    try {
      const res = await renameAccount(result.data.id, result.data.name, access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: text.split(",")[1].split(":")[1].replace(/"/g, "") };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while renaming account. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  remove: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const formData = await event.request.formData();
    const id = formData.get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while removing account. Please try again and refresh page if needed."
      };
    }
    try {
      const res = await removeAccount(id.toString(), access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: text.split(",")[1].split(":")[1].replace(/"/g, "") };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while removing account. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  }
};
