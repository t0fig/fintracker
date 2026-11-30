import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { nameSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { addTag, getTags, removeTag } from "#lib/utils/tagRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => ({ tags: await getTags(accessToken) }));
};

export const actions = {
  add: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = nameSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    return submit(form, () => addTag(result.data.name, accessToken), "Tag added.");
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const id = String(form.get("id"));
    if (form.get("confirmed") !== "1") return fail(409, { confirmDelete: id });
    return submit(form, () => removeTag(id, accessToken), "Tag deleted.");
  }
} satisfies Actions;
