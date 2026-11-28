import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { transactionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildTransaction } from "#lib/utils/builders.ts";
import { getTransaction, modifyTransaction } from "#lib/utils/transactionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [transaction, tags, categories] = await Promise.all([
      getTransaction(event.params.id, accessToken),
      getTags(accessToken),
      getCategories(accessToken)
    ]);
    return { transaction, tags, categories };
  });
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = transactionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => modifyTransaction(event.params.id, buildTransaction(result.data), accessToken),
      "Transaction saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, "/transactions?saved=modified");
  }
} satisfies Actions;
