import { getAccessToken } from "#lib/utils/requestHelpers.ts";
import { getPdfReport } from "#lib/utils/transactionRequests.ts";
import { buildExportQuery } from "#lib/utils/filters.ts";

export async function GET(event) {
  const session = event.locals.session;
  const access_token = getAccessToken(session);
  const res = await getPdfReport(buildExportQuery(event.url.searchParams), access_token);
  const options: ResponseInit = {
    status: 200,
    headers: {
      "Content-Type": "application/pdf",
      "Content-Disposition":
        res.headers.get("content-disposition") || "attachment; filename=report.pdf"
    }
  };
  const body = await res.arrayBuffer();
  return new Response(body, options);
}
