import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, loadOrFail, submit } from "#lib/utils/actions.ts";
import { buildFilterQuery } from "#lib/utils/filters.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getTransactions, importCsv, removeTransaction } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [transactions, tags] = await Promise.all([
      getTransactions("", accessToken),
      getTags(accessToken)
    ]);
    return { transactions, tags };
  });
};

export const actions = {
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    return submit(
      form,
      () => removeTransaction(String(form.get("id")), accessToken),
      "Transaction deleted."
    );
  },
  filter: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    try {
      return { filteredTransactions: await getTransactions(buildFilterQuery(form), accessToken) };
    } catch (cause) {
      return failed(form, cause);
    }
  },
  reset: async () => ({ filteredTransactions: undefined, reset: true }),
  csvImport: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = form.get("file");
    if (!(file instanceof File) || file.size === 0) {
      return fail(400, { data: {}, errorMsg: "Please choose a CSV file to import!" });
    }
    const password = form.get("password");
    let query = "";
    if (form.get("encrypted") === "true") {
      if (typeof password !== "string" || !password) {
        return fail(400, {
          data: {},
          errorMsg: "Please enter the password of the encrypted file!"
        });
      }
      query = new URLSearchParams({ encrypted: "true", password }).toString();
    }
    const body = new FormData();
    body.append("file", file);
    return submit(form, () => importCsv(query, body, accessToken), "File imported.");
  }
} satisfies Actions;
