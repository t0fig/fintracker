import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { repetitionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit, unconfirmed } from "#lib/utils/actions.ts";
import { buildRepetition } from "#lib/utils/builders.ts";
import {
  getRepetition,
  modifyRepetition,
  removeRepetition
} from "#lib/utils/repetitionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { createInlineCategory } from "#lib/utils/inlineCategory.ts";
import { getPayees } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [repetition, tags, categories, payees] = await Promise.all([
      getRepetition(event.params.id, accessToken),
      getTags(accessToken),
      getCategories(accessToken),
      getPayees(accessToken)
    ]);
    return { repetition, tags, categories, payees };
  });
};

export const actions = {
  save: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const inlineFailure = await createInlineCategory(form, accessToken);
    if (inlineFailure) return inlineFailure;
    const result = repetitionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => modifyRepetition(event.params.id, buildRepetition(result.data), accessToken),
      "Recurring transaction saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/recurring?saved=modified`);
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const unasked = unconfirmed(form);
    if (unasked) return unasked;
    const outcome = await submit(
      form,
      () => removeRepetition(event.params.id, accessToken),
      "Recurring transaction deleted."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, `/a/${event.params.account}/recurring?saved=deleted`);
  }
} satisfies Actions;
