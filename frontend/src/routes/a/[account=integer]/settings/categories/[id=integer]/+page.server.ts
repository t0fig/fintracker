import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { categorySchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit, unconfirmed } from "#lib/utils/actions.ts";
import {
  getCategories,
  getCategory,
  modifyCategory,
  removeCategory
} from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [category, categories] = await Promise.all([
      getCategory(event.params.id, accessToken),
      getCategories(accessToken)
    ]);
    return { category, groups: [...new Set(categories.map((c) => c.group))] };
  });
};

export const actions = {
  save: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = categorySchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => modifyCategory(event.params.id, result.data, accessToken),
      "Category saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/settings?saved=modified`);
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const unasked = unconfirmed(form);
    if (unasked) return unasked;
    const outcome = await submit(
      form,
      () => removeCategory(event.params.id, accessToken),
      "Category deleted."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/settings?saved=deleted`);
  }
} satisfies Actions;
