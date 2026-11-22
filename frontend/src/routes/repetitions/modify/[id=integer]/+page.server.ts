import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { zfd } from "zod-form-data";
import { z } from "zod";

import "$lib/utils/requestHelpers";
import { getAccessToken } from "$lib/utils/requestHelpers";
import { parseApiError } from "$lib/utils/apiError";
import { toWireDate } from "$lib/utils/dates";

import type { Repetition, Transaction } from "$lib/api";
import { getTags } from "$lib/utils/tagRequests";
import { getRepetitions, modifyRepetition } from "$lib/utils/repetitionRequests";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  const repetitions = await getRepetitions("", access_token);
  const repetition = repetitions.filter((r) => r.id?.toString() === event.params.id)[0];
  try {
    return {
      repetition: repetition,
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
      ),
      frequencyValue: zfd.numeric(
        z
          .number({ required_error: "Frequency value is required!" })
          .min(1, { message: "Frequency value must be a positive number!" })
      ),
      endingCount: zfd.numeric(
        z.number().min(1, { message: "Ending count must be a positive number!" }).optional()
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
    const endingType = formData.get("endingType")?.toString();
    if (endingType === "count" && !result.data.endingCount) {
      return fail(400, {
        data: Object.fromEntries(formData),
        errors: [{ message: "With selected ending condition type you should provide a count!" }],
        errorFields: ["endingCount"]
      });
    }
    const startingDate = formData.get("startDate")?.toString();
    if (!startingDate) {
      return fail(400, {
        data: Object.fromEntries(formData),
        errors: [{ message: "You should provide a starting date!" }],
        errorFields: ["startDate"]
      });
    }
    const transaction: Transaction = {
      name: result.data.name,
      amount: result.data.amount,
      category: parseFloat(formData.get("category")?.toString() || "1"),
      tags: formData.getAll("tags").map((t) => t.toString()),
      description: formData.get("description")?.toString()
    };
    const repetition: Repetition = {
      start_date: toWireDate(startingDate),
      ending_condition: {
        ending_type: endingType,
        ending_date: toWireDate(formData.get("endingDate")?.toString()),
        count: result.data.endingCount
      },
      transaction: transaction,
      frequency: {
        type: formData.get("frequencyType")?.toString(),
        value: result.data.frequencyValue
      }
    };
    try {
      const res = await modifyRepetition(event.params.id, repetition, access_token);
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
    redirect(302, "/repetitions/");
  },
  go_back: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/repetitions/");
  }
};
