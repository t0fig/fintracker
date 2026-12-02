import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { repetitionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildRepetition, type RepetitionDraft } from "#lib/utils/builders.ts";
import { readId } from "#lib/utils/filters.ts";
import { TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { nextMonthSameDay } from "#lib/utils/recurring.ts";
import { addRepetition } from "#lib/utils/repetitionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { createInlineCategory } from "#lib/utils/inlineCategory.ts";
import { getPayees, getTransaction } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const fromId = readId(event.url.searchParams.get("from"));
  return loadOrFail(async () => {
    const [tags, categories, payees, source] = await Promise.all([
      getTags(accessToken),
      getCategories(accessToken),
      getPayees(accessToken),
      fromId ? getTransaction(String(fromId), accessToken) : undefined
    ]);
    const initial: RepetitionDraft = source
      ? {
          start_date: nextMonthSameDay(source.date),
          frequency: { type: "monthly", value: 1 },
          ending_condition: { ending_type: "never" },
          transaction: { ...source, date: undefined }
        }
      : {
          start_date: todayIso(event.cookies.get(TIME_ZONE_COOKIE)),
          frequency: { type: "monthly", value: 1 }
        };
    return { tags, categories, payees, initial, from: source?.payee };
  });
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const inlineFailure = await createInlineCategory(form, accessToken);
    if (inlineFailure) return inlineFailure;
    const result = repetitionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => addRepetition(buildRepetition(result.data), accessToken),
      "Recurring transaction added."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/recurring?saved=added`);
  }
} satisfies Actions;
