import { getAccessToken } from "$lib/utils/requestHelpers";
import { getCsv } from "$lib/utils/transactionRequests";

export async function GET(event) {
  let urlParams = event.url.searchParams;
  urlParams.delete("encryptedToggle");
  if (urlParams.get("category") === "2") urlParams.set("category", "");
  const session = await event.locals.auth();
  let access_token = getAccessToken(session);
  let res = await getCsv(urlParams.toString(), access_token);
  const options: ResponseInit = {
    status: 200,
    headers: {
      "Content-Type": "text/csv",
      "Content-Disposition":
        res.headers.get("content-disposition") || "attachment; filename=export.csv"
    }
  };
  let body = await res.arrayBuffer();
  return new Response(body, options);
}
