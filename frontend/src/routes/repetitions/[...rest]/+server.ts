import { redirect } from "@sveltejs/kit";
import type { RequestHandler } from "./$types";

export const GET: RequestHandler = ({ params, url }) =>
  redirect(301, `/recurring${params.rest ? `/${params.rest}` : ""}${url.search}`);
