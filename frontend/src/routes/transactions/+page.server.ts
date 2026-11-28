import { fail, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failLoad, loadOrFail, submit } from "#lib/utils/actions.ts";
import { ApiError } from "#lib/utils/apiError.ts";
import { filterQuery, readFilter, readPaging } from "#lib/utils/filters.ts";
import { pageCount } from "#lib/utils/pagination.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { getTransactions, importCsv, removeTransaction } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const params = event.url.searchParams;
  const filter = readFilter(params);
  const { page, size } = readPaging(params);
  const canonical = (target: number) => {
    const search = filterQuery(filter);
    search.set("size", String(size));
    if (target > 1) search.set("page", String(target));
    if (params.has("saved")) search.set("saved", String(params.get("saved")));
    return search;
  };
  if (event.url.search && canonical(page).toString() !== params.toString()) {
    redirect(303, `${event.url.pathname}?${canonical(page)}`);
  }
  const query = filterQuery(filter);
  query.set("page", String(page - 1));
  query.set("size", String(size));
  const [tags, categories] = await loadOrFail(() =>
    Promise.all([getTags(accessToken), getCategories(accessToken)])
  );
  let result;
  try {
    result = await getTransactions(query, accessToken);
  } catch (cause) {
    if (cause instanceof ApiError && cause.status === 400) {
      return {
        tags,
        categories,
        filter,
        page,
        size,
        transactions: [],
        total: 0,
        filterError: cause.message
      };
    }
    return failLoad(cause);
  }
  const pages = pageCount(result.total, size);
  if (page > pages) {
    redirect(303, `${event.url.pathname}?${canonical(pages)}`);
  }
  return { tags, categories, filter, page, size, ...result, filterError: undefined };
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
  csvImport: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = form.get("file");
    if (!(file instanceof File) || file.size === 0) {
      return fail(400, { data: {}, errorMsg: "Please choose a CSV file to import!" });
    }
    const body = new FormData();
    body.append("file", file);
    const query = new URLSearchParams();
    if (form.get("encrypted") === "true") {
      const password = form.get("password");
      if (typeof password !== "string" || !password) {
        return fail(400, {
          data: {},
          errorMsg: "Please enter the password of the encrypted file!"
        });
      }
      query.set("encrypted", "true");
      body.append("password", password);
    }
    return submit(form, () => importCsv(query, body, accessToken), "File imported.");
  }
} satisfies Actions;
