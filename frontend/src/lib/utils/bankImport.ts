import { MAX_UPLOAD_BYTES } from "#lib/api.ts";
import type { components } from "#lib/api-types.ts";
import { formatDate } from "#lib/utils/dates.ts";

export type BankMapping = components["schemas"]["BankMappingDTO"];
export type BankPreview = components["schemas"]["BankPreviewDTO"];
export type BankResult = components["schemas"]["BankImportResultDTO"];
export type BankCheck = components["schemas"]["BankCheckDTO"];
export type BankCheckRow = components["schemas"]["BankCheckRowDTO"];
export type BankSkippedRow = components["schemas"]["BankSkippedRowDTO"];
export type BankLine = components["schemas"]["BankLineDTO"];
export type RestoreResult = components["schemas"]["CsvRestoreResultDTO"];

export const IMPORT_STEPS = [
  { id: "file", label: "File" },
  { id: "columns", label: "Columns" },
  { id: "check", label: "Check" },
  { id: "done", label: "Done" }
] as const;

export const COLUMN_SELECTS = [
  { name: "payee_column", label: "Name", optional: false },
  { name: "memo_column", label: "Note", optional: true }
] as const;

const ROW_STATUS = {
  new: "New",
  duplicate: "Already in the account",
  zero: "Zero amount"
} as const;

export const NO_CATEGORY = "No category yet";

export const rowStatus = (row: BankCheckRow): string => ROW_STATUS[row.status ?? "new"];

export const rowSummary = (row: BankCheckRow, categoryName: string | undefined): string =>
  [formatDate(row.date), categoryName ?? NO_CATEGORY, rowStatus(row)].join(" · ");

export const importLabel = (count: number | undefined, pending: boolean): string =>
  pending ? "Importing..." : count === 1 ? "Import 1 transaction" : `Import ${count} transactions`;

export const uncategorisedCount = (result: BankResult): number =>
  (result.imported ?? 0) - (result.categorised ?? 0);

export const fileSizeError = (size: number | undefined): string =>
  (size ?? 0) > MAX_UPLOAD_BYTES ? "The file is larger than 1 MB." : "";

export const columnValue = (mapping: BankMapping, name: string, optional: boolean) =>
  (mapping as Record<string, unknown>)[name] ?? (optional ? "" : undefined);

export type DateFormat = NonNullable<BankMapping["date_format"]>;

export const DATE_FORMATS: { value: DateFormat; example: string }[] = [
  { value: "d.M.uuuu", example: "31.12.2026" },
  { value: "uuuu-M-d", example: "2026-12-31" },
  { value: "d/M/uuuu", example: "31/12/2026" },
  { value: "M/d/uuuu", example: "12/31/2026" },
  { value: "d-M-uuuu", example: "31-12-2026" },
  { value: "d.M.uu", example: "31.12.26" },
  { value: "d/M/uu", example: "31/12/26" },
  { value: "M/d/uu", example: "12/31/26" },
  { value: "d-M-uu", example: "31-12-26" }
];

const DATE_PARTS: Record<string, string> = {
  d: "(\\d{1,2})",
  M: "(\\d{1,2})",
  uuuu: "(\\d{4})",
  uu: "(\\d{2})"
};

const pad = (value: number) => String(value).padStart(2, "0");

export const parseBankDate = (cell: string, format: DateFormat): string | null => {
  const order: string[] = [];
  const pattern = format
    .split(/([./-])/)
    .map((token) => {
      if (!(token in DATE_PARTS)) return `\\${token}`;
      order.push(token);
      return DATE_PARTS[token];
    })
    .join("");
  const match = new RegExp(`^${pattern}$`).exec(cell.trim());
  if (!match) return null;
  const part = (name: string) => Number(match[order.indexOf(name) + 1]);
  const year = order.includes("uuuu") ? part("uuuu") : 2000 + part("uu");
  const month = part("M");
  const day = part("d");
  const date = new Date(Date.UTC(year, month - 1, day));
  const real =
    date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
  return real ? `${year}-${pad(month)}-${pad(day)}` : null;
};

export const dateOptionLabel = (format: DateFormat, sample: string | undefined): string => {
  const example = DATE_FORMATS.find((option) => option.value === format)?.example ?? format;
  if (sample === undefined) return example;
  const parsed = parseBankDate(sample, format);
  return parsed ? `${sample} -> ${formatDate(parsed)}` : `${example} (does not match)`;
};

export const firstDateCell = (rows: string[][], index: number): string | undefined => {
  if (index < 0) return undefined;
  const cells = rows.map((row) => row[index] ?? "").filter((cell) => cell.trim() !== "");
  return (
    cells.find((cell) => DATE_FORMATS.some((option) => parseBankDate(cell, option.value))) ??
    cells[0]
  );
};

export const SEPARATORS = [
  { value: ",", label: "Comma" },
  { value: ";", label: "Semicolon" },
  { value: "\t", label: "Tab" }
] as const;

export const decodeText = (bytes: ArrayBuffer): string => {
  try {
    return new TextDecoder("utf-8", { fatal: true }).decode(bytes);
  } catch {
    return new TextDecoder("windows-1252").decode(bytes);
  }
};

const column = (form: FormData, name: string) => {
  const value = String(form.get(name) ?? "");
  return value === "" ? null : value;
};

const lineNumber = (value: FormDataEntryValue | null): number | null =>
  typeof value === "string" && /^[1-9]\d*$/.test(value) ? Number(value) : null;

export const lineLabel = (line: BankLine): string =>
  (line.cells ?? []).filter((cell) => cell !== "").join(" · ") || "(empty)";

export const mappingFromForm = (form: FormData): BankMapping => {
  const format = String(form.get("date_format") ?? "");
  const mode = form.get("amount_mode");
  const split = mode === "split";
  const signed = mode === "sign";
  return {
    separator: (SEPARATORS.find((option) => option.value === form.get("separator"))?.value ??
      ",") as BankMapping["separator"],
    header_row: lineNumber(form.get("header_row")),
    date_column: column(form, "date_column"),
    date_format: DATE_FORMATS.find((option) => option.value === format)?.value,
    payee_column: column(form, "payee_column"),
    memo_column: column(form, "memo_column"),
    amount_column: split ? null : column(form, "amount_column"),
    debit_column: split ? column(form, "debit_column") : null,
    credit_column: split ? column(form, "credit_column") : null,
    sign_column: signed ? column(form, "sign_column") : null,
    spending_values: signed ? spendingValues(form.get("spending_values")) : [],
    decimal_comma: form.get("decimal_comma") === "true",
    positive_is_spending: form.get("positive_is_spending") === "true"
  };
};

const spendingValues = (value: FormDataEntryValue | null): string[] =>
  typeof value === "string"
    ? value
        .split(",")
        .map((part) => part.trim())
        .filter((part) => part !== "")
    : [];

export const amountMode = (mapping: BankMapping): "single" | "split" | "sign" =>
  mapping.sign_column
    ? "sign"
    : !mapping.amount_column && (mapping.debit_column || mapping.credit_column)
      ? "split"
      : "single";

export const carriedFields = (mapping: BankMapping): [string, string][] => {
  const fields: [string, string][] = [];
  for (const [key, value] of Object.entries(mapping)) {
    if (typeof value === "boolean") {
      if (value) fields.push([key, "true"]);
    } else if (Array.isArray(value)) {
      if (value.length > 0) fields.push([key, value.join(", ")]);
    } else if (value != null) fields.push([key, String(value)]);
  }
  return fields;
};

export const skippedLine = (row: BankSkippedRow): string => `Line ${row.line}: ${row.reason}`;

export const checkSummary = (check: BankCheck): string => {
  const parts = [`${plural(check.imported ?? 0, "new transaction", "new transactions")}`];
  if (check.categorised) parts.push(`${check.categorised} with a category from your history`);
  if (check.duplicates)
    parts.push(`${plural(check.duplicates, "row is", "rows are")} already in the account`);
  if (check.zero) parts.push(`${plural(check.zero, "row has", "rows have")} a zero amount`);
  if (check.skipped?.length)
    parts.push(`${plural(check.skipped.length, "row is", "rows are")} skipped`);
  return `${parts.join(", ")}.`;
};

const plural = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

export const resultMessage = (result: BankResult): string => {
  const parts = [`Imported ${plural(result.imported ?? 0, "transaction", "transactions")}`];
  if (result.categorised) parts.push(`${result.categorised} categorized from your history`);
  if (result.duplicates) parts.push(`skipped ${result.duplicates} already in the account`);
  if (result.zero) parts.push(`skipped ${plural(result.zero, "zero amount", "zero amounts")}`);
  if (result.skipped)
    parts.push(`skipped ${plural(result.skipped, "row", "rows")} that could not be read`);
  return `${parts.join(", ")}.`;
};

export const restoreMessage = (restored: number): string =>
  `Restored ${plural(restored, "transaction", "transactions")}.`;

export const uncategorisedNote = (imported: number, uncategorised: number): string => {
  if (uncategorised <= 0) return "Everything new already has a category.";
  if (uncategorised === imported) {
    return imported === 1
      ? "The new transaction has no category yet."
      : `None of the ${imported} new transactions has a category yet.`;
  }
  return `${uncategorised} of the ${imported} new transactions have no category yet.`;
};
