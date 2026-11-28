import { getAccessToken } from "#lib/utils/session.ts";
import { exportCsv } from "#lib/utils/transactionRequests.ts";
import { exportRequest } from "#lib/utils/filters.ts";
import { todayIso } from "#lib/utils/period.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";
import type { RequestHandler } from "./$types";

export const POST: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const request = exportRequest(await event.request.formData(), todayIso());
  return proxyDownload(() => exportCsv(request, accessToken), "text/csv; charset=utf-8");
};
