import { redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { transactionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submitFor } from "#lib/utils/actions.ts";
import { withParams } from "#lib/utils/flash.ts";
import { buildTransaction } from "#lib/utils/builders.ts";
import { addTransaction, getPayees } from "#lib/utils/transactionRequests.ts";
import { createInlineCategory } from "#lib/utils/inlineCategory.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [tags, categories, payees] = await Promise.all([
      getTags(accessToken),
      getCategories(accessToken),
      getPayees(accessToken)
    ]);
    return {
      tags,
      categories,
      payees,
      today: todayIso(event.cookies.get(TIME_ZONE_COOKIE))
    };
  });
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const inlineFailure = await createInlineCategory(form, accessToken);
    if (inlineFailure) return inlineFailure;
    const result = transactionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submitFor(form, () =>
      addTransaction(buildTransaction(result.data), accessToken)
    );
    if (!("response" in outcome)) return outcome;
    const id = Number(await outcome.response.json().catch(() => 0));
    redirect(
      303,
      withParams(
        form.get("from"),
        {
          saved: "added",
          similar: result.data.category_id && id > 0 ? String(id) : undefined,
          on: result.data.date
        },
        `/a/${event.params.account}/transactions`
      )
    );
  }
} satisfies Actions;
