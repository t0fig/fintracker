import { fail, isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, invalid, loadOrFail, submit, submitFor, unconfirmed } from "#lib/utils/actions.ts";
import { parseApiError } from "#lib/utils/apiError.ts";
import { moveCategory } from "#lib/utils/categories.ts";
import { getCategories, reorderCategories } from "#lib/utils/categoryRequests.ts";
import { monthBounds, TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { nameSchema } from "#lib/utils/schemas.ts";
import { addTag, getTags, removeTag, renameTag } from "#lib/utils/tagRequests.ts";
import { getSpendingByCategory } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const thisMonth = new URLSearchParams(
    monthBounds(todayIso(event.cookies.get(TIME_ZONE_COOKIE)).slice(0, 7))
  );
  return loadOrFail(async () => {
    const [categories, spending, tags] = await Promise.all([
      getCategories(accessToken),
      getSpendingByCategory(thisMonth, accessToken),
      getTags(accessToken)
    ]);
    return {
      categories,
      tags,
      spending: Object.fromEntries(
        spending.flatMap((row) => (row.category_id === null ? [] : [[row.category_id, row.amount]]))
      ) as Record<number, number>,
      reordering: event.url.searchParams.get("reorder") === "1",
      renaming: event.url.searchParams.get("rename") ?? undefined
    };
  });
};

export const actions = {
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
    const order = moveCategory(categories, Number(form.get("id")), direction);
    const outcome = order.length
      ? await submit(form, () => reorderCategories(order, accessToken), "")
      : { successMsg: "" };
    if (isActionFailure(outcome)) return outcome;
    if (event.request.headers.get("x-sveltekit-action") !== "true") {
      redirect(
        303,
        `/a/${event.params.account}/settings?reorder=1#category-${Number(form.get("id"))}`
      );
    }
    return { moved: true };
  },
  addTag: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = nameSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submitFor(form, () => addTag(result.data.name, accessToken));
    if (!("response" in outcome)) {
      const { status, data } = outcome;
      return status === 400 || status === 409
        ? fail(status, { data: data.data, errors: [{ field: "name", message: data.errorMsg }] })
        : outcome;
    }
    redirect(303, `/a/${event.params.account}/settings?saved=tag-added`);
  },
  renameTag: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const id = String(form.get("id") ?? "");
    const result = nameSchema.safeParse(form);
    if (!result.success)
      return fail(400, { renaming: id, errorMsg: result.error.issues[0].message });
    const merge = form.get("merge") === "1";
    let res: Response;
    try {
      res = await renameTag(id, result.data.name, merge, accessToken);
    } catch (cause) {
      return failed(form, cause);
    }
    if (!res.ok) {
      const message = parseApiError(await res.text());
      if (!merge && res.status === 400 && message.includes("already exists")) {
        return { mergeTag: { id, name: result.data.name.toLowerCase() } };
      }
      return fail(res.status >= 500 ? 502 : res.status, { renaming: id, errorMsg: message });
    }
    redirect(
      303,
      `/a/${event.params.account}/settings?saved=${merge ? "tag-merged" : "tag-renamed"}`
    );
  },
  removeTag: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const id = String(form.get("id"));
    if (unconfirmed(form)) return fail(409, { confirmDelete: id });
    const outcome = await submit(form, () => removeTag(id, accessToken), "");
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/settings?saved=tag-deleted`);
  }
} satisfies Actions;
