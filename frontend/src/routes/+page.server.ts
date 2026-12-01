import type { PageServerLoad } from "./$types";
import { loadOrFail } from "#lib/utils/actions.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { sameDayLastMonth } from "#lib/utils/dashboard.ts";
import { monthBounds, shiftMonth, TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { getRepetitions } from "#lib/utils/repetitionRequests.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { getDashboard } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  if (event.locals.session === null) return { dashboard: null };
  await event.parent();
  const accessToken = getAccessToken(event);
  const today = todayIso(event.cookies.get(TIME_ZONE_COOKIE));
  const month = today.slice(0, 7);
  const { start, end } = monthBounds(month);
  const compared = sameDayLastMonth(today);
  const query = new URLSearchParams({
    start,
    end,
    compare_start: compared.start,
    compare_end: compared.end,
    months: "6"
  });

  return loadOrFail(async () => {
    const [summary, repetitions, categories] = await Promise.all([
      getDashboard(query, accessToken),
      getRepetitions(accessToken),
      getCategories(accessToken)
    ]);
    return {
      dashboard: {
        today,
        month,
        previousMonth: shiftMonth(month, -1),
        balance: summary.balance,
        income: summary.income,
        spending: summary.spending,
        lastIncome: summary.compare_income,
        lastSpending: summary.compare_spending,
        byCategory: summary.spending_by_category,
        months: summary.monthly_totals,
        upcoming: repetitions
          .filter((repetition) => repetition.next_date)
          .sort((a, b) => (a.next_date ?? "").localeCompare(b.next_date ?? ""))
          .slice(0, 5),
        recent: summary.recent,
        categories,
        uncategorised: summary.uncategorised_count
      }
    };
  });
};
