import { toWireDate } from "./dates";

/** The category radio's "any" option. The API means "any" by an empty value. */
const ANY_CATEGORY = "2";

/** Query for the filter form action: wire dates, no encryption fields. */
export const buildFilterQuery = (source: FormData): string => {
  const form = new FormData();
  for (const [key, value] of source) form.append(key, value);
  form.set("start", toWireDate(form.get("start")?.toString()) || "");
  form.set("end", toWireDate(form.get("end")?.toString()) || "");
  if (form.get("category") === ANY_CATEGORY) form.set("category", "");
  return new URLSearchParams(
    [...form]
      .filter(([key]) => !["encrypted", "encryptedToggle"].includes(key))
      .map(([key, value]) => [key, value.toString()])
  ).toString();
};

/**
 * Query for the CSV and PDF export endpoints. Dates are left as the form sent
 * them, yyyy-MM-dd, which the API also accepts; see /known-issues. `encrypted`
 * stays, because the CSV export reads it.
 */
export const buildExportQuery = (source: URLSearchParams): string => {
  const params = new URLSearchParams(source);
  params.delete("encryptedToggle");
  if (params.get("category") === ANY_CATEGORY) params.set("category", "");
  return params.toString();
};
