import type { PageServerLoad } from "./$types";
import { loadOrFail } from "#lib/utils/actions.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { isMonth, monthBounds, TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { getSpendingByCategory } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  const thisMonth = todayIso(event.cookies.get(TIME_ZONE_COOKIE)).slice(0, 7);
  const asked = event.url.searchParams.get("month") ?? "";
  const month = isMonth(asked) ? asked : thisMonth;
  return loadOrFail(async () => {
    const [categories, spending] = await Promise.all([
      getCategories(accessToken),
      getSpendingByCategory(new URLSearchParams(monthBounds(month)), accessToken)
    ]);
    return { month, thisMonth, categories, spending };
  });
};
