import { getAccessToken } from "#lib/utils/requestHelpers.ts";
import { getCsv } from "#lib/utils/transactionRequests.ts";
import { buildExportQuery } from "#lib/utils/filters.ts";

export async function GET(event) {
  const query = buildExportQuery(event.url.searchParams);
  const session = event.locals.session;
  const access_token = getAccessToken(session);
  const res = await getCsv(query, access_token);
  const options: ResponseInit = {
    status: 200,
    headers: {
      "Content-Type": "text/csv",
      "Content-Disposition":
        res.headers.get("content-disposition") || "attachment; filename=export.csv"
    }
  };
  const body = await res.arrayBuffer();
  return new Response(body, options);
}
