import { getAccessToken } from "#lib/utils/session.ts";
import { getPdfReport } from "#lib/utils/transactionRequests.ts";
import { filterQuery, readFilter } from "#lib/utils/filters.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";
import type { RequestHandler } from "./$types";

export const GET: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const query = filterQuery(readFilter(event.url.searchParams));
  return proxyDownload(() => getPdfReport(query, accessToken), "application/pdf");
};
