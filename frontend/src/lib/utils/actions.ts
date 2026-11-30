import { error, fail } from "@sveltejs/kit";
import type { z } from "zod";
import { ApiError, parseApiError } from "#lib/utils/apiError.ts";

export const UNREACHABLE = "The server could not be reached. Please try again.";

export const formValues = (form: FormData): Record<string, string | string[]> => {
  const values: Record<string, string | string[]> = {};
  for (const key of new Set(form.keys())) {
    if (key === "password") continue;
    const all = form.getAll(key).filter((value) => typeof value === "string");
    if (all.length > 0) values[key] = all.length > 1 ? all : all[0];
  }
  return values;
};

export type FieldError = { field: string; message: string };

export const invalid = (form: FormData, issues: z.core.$ZodIssue[]) =>
  fail(400, {
    data: formValues(form),
    errors: issues.map((issue): FieldError => ({
      field: String(issue.path[0] ?? ""),
      message: issue.message
    }))
  });

export const failed = (form: FormData, cause: unknown) => {
  if (cause instanceof ApiError) {
    const status = cause.status >= 500 ? 502 : cause.status;
    return fail(status, { data: formValues(form), errorMsg: cause.message });
  }
  console.error("API call failed:", cause);
  return fail(502, { data: formValues(form), errorMsg: UNREACHABLE });
};

export const submit = async (form: FormData, call: () => Promise<Response>, successMsg: string) => {
  const outcome = await submitFor(form, call);
  return "response" in outcome ? { successMsg } : outcome;
};

export const submitFor = async (form: FormData, call: () => Promise<Response>) => {
  let res: Response;
  try {
    res = await call();
  } catch (cause) {
    console.error("API call failed:", cause);
    return fail(502, { data: formValues(form), errorMsg: UNREACHABLE });
  }
  if (!res.ok) {
    const errorMsg = parseApiError(await res.text());
    return fail(res.status >= 500 ? 502 : res.status, { data: formValues(form), errorMsg });
  }
  return { response: res };
};

export const unconfirmed = (form: FormData) =>
  form.get("confirmed") === "1" ? undefined : fail(409, { confirmDelete: true as const });

export const failLoad = (cause: unknown): never => {
  if (cause instanceof ApiError && cause.status === 404) {
    error(404, cause.message);
  }
  console.error("Loading the page failed:", cause);
  error(502, UNREACHABLE);
};

export const loadOrFail = async <T>(load: () => Promise<T>): Promise<T> => {
  try {
    return await load();
  } catch (cause) {
    return failLoad(cause);
  }
};
