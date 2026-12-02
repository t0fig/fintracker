import { fail, isActionFailure, redirect } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, failLoad, invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import { ApiError } from "#lib/utils/apiError.ts";
import { buildTransaction } from "#lib/utils/builders.ts";
import {
  API_PAGE,
  apiQuery,
  filterQuery,
  PAGE_STEP,
  pageQueries,
  readFilter,
  readId,
  readLimit
} from "#lib/utils/filters.ts";
import { withParams } from "#lib/utils/flash.ts";
import { readPeriod, TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { uncategorisedLike } from "#lib/utils/prompts.ts";
import { categoriseSchema, similarSchema } from "#lib/utils/schemas.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import {
  addTransaction,
  categoriseInBatches,
  categoriseTransactions,
  getIncome,
  getSpending,
  getTransaction,
  getTransactions
} from "#lib/utils/transactionRequests.ts";
import { decodeUndo } from "#lib/utils/undo.ts";

const KEPT = ["select", "similar", "undo", "saved", "on"] as const;

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const params = event.url.searchParams;
  const filter = readFilter(params);
  const limit = readLimit(params);
  const selecting = params.get("select") === "1";
  const canonical = filterQuery(filter);
  if (limit > PAGE_STEP) canonical.set("limit", String(limit));
  for (const name of KEPT) {
    const value = params.get(name);
    if (name === "select" ? value === "1" : name === "similar" ? readId(value) : value) {
      canonical.set(name, String(value));
    }
  }
  if (event.url.search && canonical.toString() !== params.toString()) {
    redirect(303, `${event.url.pathname}${canonical.size ? `?${canonical}` : ""}`);
  }

  const today = todayIso(event.cookies.get(TIME_ZONE_COOKIE));
  const period = readPeriod(filter, today);
  const query = apiQuery(filter, today);
  const totalsQuery = apiQuery({ ...filter, type: "" }, today);
  const [tags, categories] = await loadOrFail(() =>
    Promise.all([getTags(accessToken), getCategories(accessToken)])
  );
  const base = { tags, categories, filter, period, today, limit, selecting };
  try {
    const [pages, income, spending] = await Promise.all([
      Promise.all(
        pageQueries(query, limit).map((pageQuery) => getTransactions(pageQuery, accessToken))
      ),
      getIncome(accessToken, totalsQuery),
      getSpending(accessToken, totalsQuery)
    ]);
    const result = {
      transactions: pages.flatMap((one) => one.transactions).slice(0, limit),
      total: pages[0]?.total ?? 0
    };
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
      () => categoriseInBatches(result.data.ids, result.data.category_id, accessToken),
      "Category updated."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(
      303,
      withParams(
        form.get("return_to"),
        { saved: "categorised" },
        `/a/${event.params.account}/transactions`
      )
    );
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
        uncategorisedLike(transaction.payee, transaction.type, API_PAGE),
        accessToken
      );
      ids = transactions.map((t) => t.id);
    } catch (cause) {
      return failed(form, cause);
    }
    if (categoryId === null || ids.length === 0) {
      return fail(400, { errorMsg: "There is nothing left to categorize." });
    }
    const outcome = await submit(
      form,
      () => categoriseTransactions(ids, categoryId, accessToken),
      "Category updated."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(
      303,
      withParams(
        form.get("return_to"),
        { saved: "categorised" },
        `/a/${event.params.account}/transactions`
      )
    );
  },
  undo: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const deleted = decodeUndo(String(form.get("token") ?? ""));
    if (!deleted) return fail(400, { errorMsg: "That transaction can no longer be restored." });
    const outcome = await submit(
      form,
      () =>
        addTransaction(
          buildTransaction({
            ...deleted,
            category_id: deleted.category_id ?? undefined,
            tags: deleted.tags ?? [],
            memo: deleted.memo ?? ""
          }),
          accessToken
        ),
      "Transaction restored."
    );
    if (isActionFailure(outcome)) return outcome;
    redirect(
      303,
      withParams(
        form.get("return_to"),
        { saved: "restored" },
        `/a/${event.params.account}/transactions`
      )
    );
  }
} satisfies Actions;
