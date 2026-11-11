import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { zfd } from "zod-form-data";
import { z } from "zod";

import "$lib/utils/requestHelpers";
import { getAccessToken } from "$lib/utils/requestHelpers";
import { addTag, getTags, removeTag } from "$lib/utils/tagRequests";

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
      const res = await addTag(result.data.name, access_token);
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
      const res = await removeTag(id.toString(), access_token);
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
