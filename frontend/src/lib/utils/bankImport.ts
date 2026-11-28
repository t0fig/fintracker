import type { components } from "#lib/api-types.ts";

export type BankMapping = components["schemas"]["BankMappingDTO"];
export type BankPreview = components["schemas"]["BankPreviewDTO"];
export type BankResult = components["schemas"]["BankImportResultDTO"];

export const DATE_FORMATS: { value: NonNullable<BankMapping["date_format"]>; example: string }[] = [
  { value: "dd.MM.uuuu", example: "31.12.2026" },
  { value: "uuuu-MM-dd", example: "2026-12-31" },
  { value: "dd/MM/uuuu", example: "31/12/2026" },
  { value: "MM/dd/uuuu", example: "12/31/2026" },
  { value: "dd-MM-uuuu", example: "31-12-2026" }
];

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

export const mappingFromForm = (form: FormData): BankMapping => {
  const format = String(form.get("date_format") ?? "");
  return {
    separator: (SEPARATORS.find((option) => option.value === form.get("separator"))?.value ??
      ",") as BankMapping["separator"],
    date_column: column(form, "date_column"),
    date_format: DATE_FORMATS.find((option) => option.value === format)?.value,
    payee_column: column(form, "payee_column"),
    memo_column: column(form, "memo_column"),
    amount_column: column(form, "amount_column"),
    debit_column: column(form, "debit_column"),
    credit_column: column(form, "credit_column"),
    decimal_comma: form.get("decimal_comma") === "true",
    positive_is_spending: form.get("positive_is_spending") === "true"
  };
};

const plural = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

export const resultMessage = (result: BankResult): string => {
  const parts = [`Imported ${plural(result.imported ?? 0, "transaction", "transactions")}`];
  if (result.categorised) parts.push(`${result.categorised} categorised from your history`);
  if (result.duplicates)
    parts.push(`skipped ${plural(result.duplicates, "duplicate", "duplicates")}`);
  if (result.zero) parts.push(`skipped ${plural(result.zero, "zero amount", "zero amounts")}`);
  return `${parts.join(", ")}.`;
};
