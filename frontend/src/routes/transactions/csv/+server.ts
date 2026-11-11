import { getAccessToken } from "$lib/utils/requestHelpers";
import { getCsv } from "$lib/utils/transactionRequests";

export async function GET(event) {
  const urlParams = event.url.searchParams;
  urlParams.delete("encryptedToggle");
  if (urlParams.get("category") === "2") urlParams.set("category", "");
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  const res = await getCsv(urlParams.toString(), access_token);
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
