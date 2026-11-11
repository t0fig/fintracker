import { getAccessToken } from "$lib/utils/requestHelpers";
import { getPdfReport } from "$lib/utils/transactionRequests";

export async function GET(event) {
  const session = await event.locals.auth();
  const access_token = getAccessToken(session);
  const urlParams = event.url.searchParams;
  urlParams.delete("encryptedToggle");
  if (urlParams.get("category") === "2") urlParams.set("category", "");
  const res = await getPdfReport(urlParams.toString(), access_token);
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
