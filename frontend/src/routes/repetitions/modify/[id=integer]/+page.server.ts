import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { repetitionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildRepetition } from "#lib/utils/builders.ts";
import { getRepetition, modifyRepetition } from "#lib/utils/repetitionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [repetition, tags, categories] = await Promise.all([
      getRepetition(event.params.id, accessToken),
      getTags(accessToken),
      getCategories(accessToken)
    ]);
    return { repetition, tags, categories };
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
      () => modifyRepetition(event.params.id, buildRepetition(result.data), accessToken),
      "Scheduled transaction saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, "/repetitions?saved=modified");
  }
} satisfies Actions;
