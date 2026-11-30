import { getAccessToken } from "#lib/utils/session.ts";
import { getPdfReport } from "#lib/utils/transactionRequests.ts";
import { apiQuery, readFilter } from "#lib/utils/filters.ts";
import { TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";
import type { RequestHandler } from "./$types";

export const GET: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const today = todayIso(event.cookies.get(TIME_ZONE_COOKIE));
  const query = apiQuery(readFilter(event.url.searchParams), today);
  return proxyDownload(() => getPdfReport(query, accessToken), "application/pdf");
};
