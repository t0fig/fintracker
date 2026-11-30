import { isActionFailure } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, loadOrFail, submit } from "#lib/utils/actions.ts";
import { moveCategory } from "#lib/utils/categories.ts";
import { applyCategoryUpdates, getCategories } from "#lib/utils/categoryRequests.ts";
import { monthBounds, todayIso } from "#lib/utils/period.ts";
import { getSpendingByCategory } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const thisMonth = new URLSearchParams(monthBounds(todayIso().slice(0, 7)));
  return loadOrFail(async () => {
    const [categories, spending] = await Promise.all([
      getCategories(accessToken),
      getSpendingByCategory(thisMonth, accessToken)
    ]);
    return {
      categories,
      spending: Object.fromEntries(
        spending.flatMap((row) => (row.category_id === null ? [] : [[row.category_id, row.amount]]))
      ) as Record<number, number>,
      reordering: event.url.searchParams.get("reorder") === "1"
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
    const updates = moveCategory(categories, Number(form.get("id")), direction);
    const outcome = await submit(form, () => applyCategoryUpdates(updates, accessToken), "");
    return isActionFailure(outcome) ? outcome : { moved: true };
  }
} satisfies Actions;
