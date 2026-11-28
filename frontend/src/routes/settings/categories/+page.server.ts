import type { Actions, PageServerLoad } from "./$types";
import { categorySchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { moveCategory } from "#lib/utils/categories.ts";
import {
  addCategory,
  applyCategoryUpdates,
  getCategories,
  removeCategory
} from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => ({ categories: await getCategories(accessToken) }));
};

export const actions = {
  add: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = categorySchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    return submit(form, () => addCategory(result.data, accessToken), "Category added.");
  },
  move: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const direction = form.get("direction") === "up" ? "up" : "down";
    let categories;
    try {
      categories = await getCategories(accessToken);
    } catch (cause) {
      return failed(form, cause);
    }
    const updates = moveCategory(categories, Number(form.get("id")), direction);
    return submit(form, () => applyCategoryUpdates(updates, accessToken), "Category moved.");
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const id = String(form.get("id"));
    return submit(form, () => removeCategory(id, accessToken), "Category deleted.");
  }
} satisfies Actions;
