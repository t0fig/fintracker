import { getAccessToken } from "#lib/utils/session.ts";
import { getPdfReport } from "#lib/utils/transactionRequests.ts";
import { buildExportQuery } from "#lib/utils/filters.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";
import type { RequestHandler } from "./$types";

export const GET: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const query = buildExportQuery(event.url.searchParams, false);
  return proxyDownload(() => getPdfReport(query, accessToken), "application/pdf");
};
