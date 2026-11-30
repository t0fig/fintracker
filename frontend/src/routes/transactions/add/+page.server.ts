import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { transactionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildTransaction } from "#lib/utils/builders.ts";
import { addTransaction, getPayees } from "#lib/utils/transactionRequests.ts";
import { createInlineCategory } from "#lib/utils/inlineCategory.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [tags, categories, payees] = await Promise.all([
      getTags(accessToken),
      getCategories(accessToken),
      getPayees(accessToken)
    ]);
    return { tags, categories, payees };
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
    const outcome = await submit(
      form,
      () => addTransaction(buildTransaction(result.data), accessToken),
      "Transaction added."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, "/transactions?saved=added");
  }
} satisfies Actions;
