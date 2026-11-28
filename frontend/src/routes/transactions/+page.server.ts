import { redirect } from "@sveltejs/kit";
import type { PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { failLoad, loadOrFail } from "#lib/utils/actions.ts";
import { ApiError } from "#lib/utils/apiError.ts";
import { apiQuery, filterQuery, PAGE_STEP, readFilter, readLimit } from "#lib/utils/filters.ts";
import { readPeriod, todayIso } from "#lib/utils/period.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { getTags } from "#lib/utils/tagRequests.ts";
import {
  getBalance,
  getIncome,
  getSpending,
  getTransactions
} from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const params = event.url.searchParams;
  const filter = readFilter(params);
  const limit = readLimit(params);
  const canonical = filterQuery(filter);
  if (limit > PAGE_STEP) canonical.set("limit", String(limit));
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
  const base = { tags, categories, balance, filter, period, today, limit };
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
