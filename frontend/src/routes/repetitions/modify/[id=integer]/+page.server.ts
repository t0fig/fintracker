import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { repetitionSchema } from "#lib/utils/schemas.ts";

import "#lib/utils/requestHelpers.ts";
import { getAccessToken } from "#lib/utils/requestHelpers.ts";
import { parseApiError } from "#lib/utils/apiError.ts";
import { buildRepetition, validateRepetitionForm } from "#lib/utils/builders.ts";

import type { Repetition } from "#lib/api.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getRepetitions, modifyRepetition } from "#lib/utils/repetitionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const session = event.locals.session;
  const access_token = getAccessToken(session);
  const repetitions = await getRepetitions("", access_token);
  const repetition = repetitions.filter((r) => r.id?.toString() === event.params.id)[0];
  try {
    return {
      repetition: repetition,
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
    const schema = repetitionSchema;
    const result = schema.safeParse(formData);
    if (!result.success) {
      const data = {
        data: Object.fromEntries(formData),
        errors: result.error.issues,
        errorFields: result.error.issues.map((i) => i.path[0])
      };
      return fail(400, data);
    }
    const problem = validateRepetitionForm(formData, result.data);
    if (problem) {
      return fail(400, {
        data: Object.fromEntries(formData),
        errors: [{ message: problem.message }],
        errorFields: [problem.field]
      });
    }
    const repetition: Repetition = buildRepetition(formData, result.data);
    try {
      const res = await modifyRepetition(event.params.id, repetition, access_token);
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
    redirect(302, "/repetitions/");
  },
  go_back: async (event) => {
    const session = event.locals.session;
    if (!session) {
      redirect(302, "/");
    }
    redirect(302, "/repetitions/");
  }
};
