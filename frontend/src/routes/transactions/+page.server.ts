import { fail, isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import type { Category } from "#lib/api.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, failLoad, invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { ApiError } from "#lib/utils/apiError.ts";
import {
  apiQuery,
  filterQuery,
  listReturn,
  MAX_LIMIT,
  PAGE_STEP,
  readFilter,
  readId,
  readLimit
} from "#lib/utils/filters.ts";
import { readPeriod, todayIso } from "#lib/utils/period.ts";
import { categoriseSchema, similarSchema } from "#lib/utils/schemas.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import {
  categoriseTransactions,
  getBalance,
  getIncome,
  getSpending,
  getTransaction,
  getTransactions
} from "#lib/utils/transactionRequests.ts";

const uncategorisedLike = (payee: string, type: string, size: number) =>
  new URLSearchParams({ payee, type, category_id: "none", size: String(size) });

const similarPrompt = async (id: number, categories: Category[], accessToken: string) => {
  try {
    const transaction = await getTransaction(String(id), accessToken);
    const category = categories.find((c) => c.id === transaction.category_id);
    if (!category) return undefined;
    const { total } = await getTransactions(
      uncategorisedLike(transaction.payee, transaction.type, 1),
      accessToken
    );
    return total > 0
      ? { id, payee: transaction.payee, category: category.name, count: total }
      : undefined;
  } catch {
    return undefined;
  }
};

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const params = event.url.searchParams;
  const filter = readFilter(params);
  const limit = readLimit(params);
  const selecting = params.get("select") === "1";
  const similarId = readId(params.get("similar"));
  const canonical = filterQuery(filter);
  if (limit > PAGE_STEP) canonical.set("limit", String(limit));
  if (selecting) canonical.set("select", "1");
  if (similarId) canonical.set("similar", String(similarId));
  if (params.has("saved")) canonical.set("saved", String(params.get("saved")));
  if (event.url.search && canonical.toString() !== params.toString()) {
    redirect(303, `${event.url.pathname}${canonical.size ? `?${canonical}` : ""}`);
  }

  const today = todayIso();
  const period = readPeriod(filter, today);
  const query = apiQuery(filter, today);
  const totalsQuery = apiQuery({ ...filter, type: "" }, today);
  const [tags, categories, balance] = await loadOrFail(() =>
    Promise.all([getTags(accessToken), getCategories(accessToken), getBalance(accessToken)])
  );
  const similar = similarId ? await similarPrompt(similarId, categories, accessToken) : undefined;
  const base = { tags, categories, balance, filter, period, today, limit, selecting, similar };
  try {
    const listQuery = new URLSearchParams(query);
    listQuery.set("size", String(limit));
    const [result, income, spending] = await Promise.all([
      getTransactions(listQuery, accessToken),
      getIncome(accessToken, totalsQuery),
      getSpending(accessToken, totalsQuery)
    ]);
    return { ...base, ...result, income, spending, filterError: undefined };
  } catch (cause) {
    if (cause instanceof ApiError && cause.status === 400) {
      return {
        ...base,
        transactions: [],
        total: 0,
        income: 0,
        spending: 0,
        filterError: cause.message
      };
    }
    return failLoad(cause);
  }
};

export const actions = {
  categorise: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = categoriseSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    const outcome = await submit(
      form,
      () => categoriseTransactions(result.data.ids, result.data.category_id, accessToken),
      "Category updated."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, listReturn(form.get("return_to"), "categorised"));
  },
  similar: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = similarSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    let ids: number[];
    let categoryId: number | null;
    try {
      const transaction = await getTransaction(String(result.data.id), accessToken);
      categoryId = transaction.category_id;
      const { transactions } = await getTransactions(
        uncategorisedLike(transaction.payee, transaction.type, MAX_LIMIT),
        accessToken
      );
      ids = transactions.map((t) => t.id);
    } catch (cause) {
      return failed(form, cause);
    }
    if (categoryId === null || ids.length === 0) {
      return fail(400, { errorMsg: "There is nothing left to categorise." });
    }
    const outcome = await submit(
      form,
      () => categoriseTransactions(ids, categoryId, accessToken),
      "Category updated."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(303, listReturn(form.get("return_to"), "categorised"));
  }
} satisfies Actions;
