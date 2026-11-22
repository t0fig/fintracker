import { getAccessToken } from "$lib/utils/requestHelpers";
import { parseApiError } from "$lib/utils/apiError";
import { getTags } from "$lib/utils/tagRequests";
import type { Actions, PageServerLoad } from "./$types";
import { redirect } from "@sveltejs/kit";
import { getRepetitions, removeRepetition } from "$lib/utils/repetitionRequests";

export const load: PageServerLoad = async (event) => {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  try {
    return {
      repetitions: await getRepetitions("", access_token),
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
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/repetitions/add/");
  },
  remove: async (event) => {
    const session = await event.locals.auth();
    const access_token = getAccessToken(session);
    const id = (await event.request.formData()).get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    try {
      const res = await removeRepetition(id.toString(), access_token);
      if (res.status !== 200) {
        const text = await res.text();
        return { errorMsg: parseApiError(text) };
      }
    } catch (e) {
      return {
        errorMsg:
          "Unexpected error occurred while removing transaction. Please try again and refresh page if needed."
      };
    }
    return {
      errorMsg: undefined
    };
  },
  modify: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      redirect(302, "/");
    }
    const id = (await event.request.formData()).get("id");
    if (!id) {
      return {
        errorMsg:
          "Unexpected error occurred while switching accounts. Please try again and refresh page if needed."
      };
    }
    redirect(302, `/repetitions/modify/${id}`);
  }
};
