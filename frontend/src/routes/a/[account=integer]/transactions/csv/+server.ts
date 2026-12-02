import { getAccessToken } from "#lib/utils/session.ts";
import { exportCsv } from "#lib/utils/transactionRequests.ts";
import { exportRequest } from "#lib/utils/filters.ts";
import { TIME_ZONE_COOKIE, todayIso } from "#lib/utils/period.ts";
import { proxyDownload } from "#lib/utils/downloads.ts";
import type { RequestHandler } from "./$types";

export const POST: RequestHandler = async (event) => {
  const accessToken = getAccessToken(event);
  const today = todayIso(event.cookies.get(TIME_ZONE_COOKIE));
  const request = exportRequest(await event.request.formData(), today);
  return proxyDownload(() => exportCsv(request, accessToken), "text/csv; charset=utf-8");
};
