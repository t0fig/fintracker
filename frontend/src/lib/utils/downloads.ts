import { error } from "@sveltejs/kit";
import { UNREACHABLE } from "#lib/utils/actions.ts";
import { parseApiError } from "#lib/utils/apiError.ts";

export const proxyDownload = async (
  call: () => Promise<Response>,
  contentType: string
): Promise<Response> => {
  let res: Response;
  try {
    res = await call();
  } catch (cause) {
    console.error("Download failed:", cause);
    error(502, UNREACHABLE);
  }
  if (!res.ok) {
    error(res.status >= 500 ? 502 : res.status, parseApiError(await res.text()));
  }
  return new Response(res.body, {
    headers: {
      "Content-Type": contentType,
      "Content-Disposition": res.headers.get("content-disposition") ?? "attachment"
    }
  });
};
