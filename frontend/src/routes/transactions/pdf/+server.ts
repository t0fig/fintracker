import { getAccessToken } from "$lib/utils/requestHelpers";
import { getPdfReport } from "$lib/utils/transactionRequests";
import { buildExportQuery } from "$lib/utils/filters";

export async function GET(event) {
  const session = await event.locals.auth();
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
