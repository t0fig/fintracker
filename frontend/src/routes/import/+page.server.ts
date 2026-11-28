import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, submit } from "#lib/utils/actions.ts";
import { decodeText, mappingFromForm, resultMessage } from "#lib/utils/bankImport.ts";
import { importBank, previewBank } from "#lib/utils/importRequests.ts";
import { importCsv } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = (event) => {
  getAccessToken(event);
  return {};
};

const readFile = async (form: FormData) => {
  const file = form.get("file");
  if (!(file instanceof File) || file.size === 0) return { error: "Please choose a CSV file!" };
  if (file.size > MAX_UPLOAD_BYTES) return { error: "The file is larger than 1 MB." };
  return { content: decodeText(await file.arrayBuffer()) };
};

export const actions = {
  fintracker: async (event) => {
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
  },
  preview: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = await readFile(form);
    if (file.error !== undefined) return fail(400, { data: {}, errorMsg: file.error });
    try {
      const preview = await previewBank(file.content, undefined, accessToken);
      return { bank: { content: file.content, preview, mapping: preview.guess } };
    } catch (cause) {
      return failed(form, cause);
    }
  },
  bank: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const content = String(form.get("content") ?? "");
    const mapping = mappingFromForm(form);
    try {
      const result = await importBank(content, mapping, accessToken);
      return { successMsg: resultMessage(result) };
    } catch (cause) {
      const failure = failed(form, cause);
      try {
        const preview = await previewBank(content, mapping.separator, accessToken);
        return fail(failure.status, {
          errorMsg: failure.data.errorMsg,
          bank: { content, preview, mapping }
        });
      } catch {
        return failure;
      }
    }
  }
} satisfies Actions;
