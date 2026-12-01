import type { PageServerLoad } from "./$types";
import { loadOrFail } from "#lib/utils/actions.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { sameDayLastMonth } from "#lib/utils/dashboard.ts";
import { monthBounds, shiftMonth, TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { getRepetitions } from "#lib/utils/repetitionRequests.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import {
  getBalance,
  getIncome,
  getMonthlyTotals,
  getSpending,
  getSpendingByCategory,
  getTransactions
} from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  if (event.locals.session === null) return { dashboard: null };
  await event.parent();
  const accessToken = getAccessToken(event);
  const today = todayIso(event.cookies.get(TIME_ZONE_COOKIE));
  const month = today.slice(0, 7);
  const previousMonth = shiftMonth(month, -1);
  const range = (bounds: { start: string; end: string }) => new URLSearchParams(bounds);
  const thisMonth = range(monthBounds(month));
  const lastMonth = range(sameDayLastMonth(today));
  const recent = new URLSearchParams({ size: "5" });
  const uncategorised = new URLSearchParams({ category_id: "none", size: "1" });

  return loadOrFail(async () => {
    const [
      balance,
      income,
      spending,
      lastIncome,
      lastSpending,
      byCategory,
      months,
      repetitions,
      latest,
      categories,
      unsorted
    ] = await Promise.all([
      getBalance(accessToken),
      getIncome(accessToken, thisMonth),
      getSpending(accessToken, thisMonth),
      getIncome(accessToken, lastMonth),
      getSpending(accessToken, lastMonth),
      getSpendingByCategory(thisMonth, accessToken),
      getMonthlyTotals(6, accessToken),
      getRepetitions(accessToken),
      getTransactions(recent, accessToken),
      getCategories(accessToken),
      getTransactions(uncategorised, accessToken)
    ]);
    return {
      dashboard: {
        today,
        month,
        previousMonth,
        balance,
        income,
        spending,
        lastIncome,
        lastSpending,
        byCategory,
        months,
        upcoming: repetitions
          .filter((repetition) => repetition.next_date)
          .sort((a, b) => (a.next_date ?? "").localeCompare(b.next_date ?? ""))
          .slice(0, 5),
        recent: latest.transactions,
        categories,
        uncategorised: unsorted.total
      }
    };
  });
};
