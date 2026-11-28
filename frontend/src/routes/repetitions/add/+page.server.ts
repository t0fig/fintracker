import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { repetitionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildRepetition } from "#lib/utils/builders.ts";
import { addRepetition } from "#lib/utils/repetitionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [tags, categories] = await Promise.all([
      getTags(accessToken),
      getCategories(accessToken)
    ]);
    return { tags, categories };
  });
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = repetitionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => addRepetition(buildRepetition(result.data), accessToken),
      "Scheduled transaction added."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, "/repetitions?saved=added");
  }
} satisfies Actions;
