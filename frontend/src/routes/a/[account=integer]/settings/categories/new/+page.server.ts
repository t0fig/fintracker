import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { categorySchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { addCategory, getCategories } from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const categories = await getCategories(accessToken);
    return { groups: [...new Set(categories.map((c) => c.group))] };
  });
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = categorySchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => addCategory(result.data, accessToken),
      "Category added."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/settings?saved=added`);
  }
} satisfies Actions;
