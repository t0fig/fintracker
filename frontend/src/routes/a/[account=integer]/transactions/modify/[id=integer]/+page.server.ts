import { isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { transactionSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { withParams } from "#lib/utils/flash.ts";
import { encodeUndo } from "#lib/utils/undo.ts";
import { buildTransaction } from "#lib/utils/builders.ts";
import {
  getPayees,
  getTransaction,
  modifyTransaction,
  removeTransaction
} from "#lib/utils/transactionRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { createInlineCategory } from "#lib/utils/inlineCategory.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [transaction, tags, categories, payees] = await Promise.all([
      getTransaction(event.params.id, accessToken),
      getTags(accessToken),
      getCategories(accessToken),
      getPayees(accessToken)
    ]);
    return { transaction, tags, categories, payees };
  });
};

export const actions = {
  save: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const inlineFailure = await createInlineCategory(form, accessToken);
    if (inlineFailure) return inlineFailure;
    const result = transactionSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => modifyTransaction(event.params.id, buildTransaction(result.data), accessToken),
      "Transaction saved."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(
      303,
      withParams(
        form.get("from"),
        {
          saved: "modified",
          similar: result.data.category_id ? event.params.id : undefined,
          on: result.data.date
        },
        `/a/${event.params.account}/transactions`
      )
    );
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    let token: string;
    try {
      token = encodeUndo(await getTransaction(event.params.id, accessToken));
    } catch (cause) {
      return failed(form, cause);
    }
    const outcome = await submit(
      form,
      () => removeTransaction(event.params.id, accessToken),
      "Transaction deleted."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(
      303,
      withParams(form.get("from"), { undo: token }, `/a/${event.params.account}/transactions`)
    );
  }
} satisfies Actions;
