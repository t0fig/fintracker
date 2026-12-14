import { error } from "@sveltejs/kit";
import type { PageServerLoad } from "./$types";
import { configuredPrivacyNotice } from "#lib/server/privacy.ts";

export const load: PageServerLoad = () => {
  const notice = configuredPrivacyNotice();
  if (!notice) error(404, "Not found");
  return { notice };
};
