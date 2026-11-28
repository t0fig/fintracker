import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { submit } from "#lib/utils/actions.ts";
import { importCsv } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = (event) => {
  getAccessToken(event);
  return {};
};

export const actions = {
  default: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = form.get("file");
    if (!(file instanceof File) || file.size === 0) {
      return fail(400, { data: {}, errorMsg: "Please choose a CSV file to import!" });
    }
    const body = new FormData();
    body.append("file", file);
    const query = new URLSearchParams();
    if (form.get("encrypted") === "true") {
      const password = form.get("password");
      if (typeof password !== "string" || !password) {
        return fail(400, {
          data: {},
          errorMsg: "Please enter the password of the encrypted file!"
        });
      }
      query.set("encrypted", "true");
      body.append("password", password);
    }
    return submit(form, () => importCsv(query, body, accessToken), "File imported.");
  }
} satisfies Actions;
