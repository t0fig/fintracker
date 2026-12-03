import { fail } from "@sveltejs/kit";
import type { Actions, PageServerLoad } from "./$types";
import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { failed, loadOrFail, submitFor } from "#lib/utils/actions.ts";
import {
  decodeText,
  mappingFromForm,
  restoreMessage,
  resultMessage,
  type BankMapping,
  type RestoreResult
} from "#lib/utils/bankImport.ts";
import { getCategories } from "#lib/utils/categoryRequests.ts";
import { checkBank, importBank, previewBank } from "#lib/utils/importRequests.ts";
import { importCsv } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return { categories: await loadOrFail(() => getCategories(accessToken)) };
};

const readFile = async (form: FormData) => {
  const file = form.get("file");
  if (!(file instanceof File) || file.size === 0) return { error: "Choose a CSV file." };
  if (file.size > MAX_UPLOAD_BYTES) return { error: "The file is larger than 1 MB." };
  return { content: decodeText(await file.arrayBuffer()) };
};

const columnsStep = async (
  content: string,
  mapping: BankMapping | undefined,
  accessToken: string
) => {
  const preview = await previewBank(content, mapping?.separator, mapping?.header_row, accessToken);
  return { step: "columns" as const, content, preview, mapping: mapping ?? preview.guess };
};

const backToColumns = async (
  form: FormData,
  cause: unknown,
  content: string,
  mapping: BankMapping,
  accessToken: string
) => {
  const failure = failed(form, cause);
  try {
    return fail(failure.status, {
      errorMsg: failure.data.errorMsg,
      bank: await columnsStep(content, mapping, accessToken)
    });
  } catch {
    return failure;
  }
};

export const actions = {
  fintracker: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = form.get("file");
    if (!(file instanceof File) || file.size === 0) {
      return fail(400, { data: {}, errorMsg: "Choose a Fintracker export to restore." });
    }
    const body = new FormData();
    body.append("file", file);
    const query = new URLSearchParams();
    if (form.get("encrypted") === "true") {
      const password = form.get("password");
      if (typeof password !== "string" || !password) {
        return fail(400, {
          data: {},
          errorMsg: "Enter the password of the encrypted file."
        });
      }
      query.set("encrypted", "true");
      body.append("password", password);
    }
    const outcome = await submitFor(form, () => importCsv(query, body, accessToken));
    if (!("response" in outcome)) return outcome;
    const result: RestoreResult = await outcome.response.json();
    return { successMsg: restoreMessage(result.restored ?? 0) };
  },
  preview: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const file = await readFile(form);
    if (file.error !== undefined) return fail(400, { data: {}, errorMsg: file.error });
    try {
      return { bank: await columnsStep(file.content, undefined, accessToken) };
    } catch (cause) {
      return failed(form, cause);
    }
  },
  columns: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const content = String(form.get("content") ?? "");
    try {
      return { bank: await columnsStep(content, mappingFromForm(form), accessToken) };
    } catch (cause) {
      return failed(form, cause);
    }
  },
  header: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const content = String(form.get("content") ?? "");
    const { separator, header_row } = mappingFromForm(form);
    const useSaved = form.get("use_saved") !== "false";
    try {
      const preview = await previewBank(content, separator, header_row, accessToken, useSaved);
      return { bank: { step: "columns" as const, content, preview, mapping: preview.guess } };
    } catch (cause) {
      return failed(form, cause);
    }
  },
  check: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const content = String(form.get("content") ?? "");
    const mapping = mappingFromForm(form);
    try {
      const check = await checkBank(content, mapping, accessToken);
      return { bank: { step: "check" as const, content, mapping, check } };
    } catch (cause) {
      return backToColumns(form, cause, content, mapping, accessToken);
    }
  },
  bank: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const content = String(form.get("content") ?? "");
    const mapping = mappingFromForm(form);
    try {
      const result = await importBank(content, mapping, accessToken);
      return { summary: resultMessage(result), imported: result };
    } catch (cause) {
      return backToColumns(form, cause, content, mapping, accessToken);
    }
  }
} satisfies Actions;
