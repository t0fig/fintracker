import type { PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { loadOrFail } from "#lib/utils/actions.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { getRepetitions } from "#lib/utils/repetitionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [repetitions, categories] = await Promise.all([
      getRepetitions(accessToken),
      getCategories(accessToken)
    ]);
    return { repetitions, categories, today: todayIso(event.cookies.get(TIME_ZONE_COOKIE)) };
  });
};
