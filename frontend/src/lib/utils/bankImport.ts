import type { components } from "#lib/api-types.ts";

export type BankMapping = components["schemas"]["BankMappingDTO"];
export type BankPreview = components["schemas"]["BankPreviewDTO"];
export type BankResult = components["schemas"]["BankImportResultDTO"];
export type BankCheck = components["schemas"]["BankCheckDTO"];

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
  const split = form.get("amount_mode") === "split";
  return {
    separator: (SEPARATORS.find((option) => option.value === form.get("separator"))?.value ??
      ",") as BankMapping["separator"],
    date_column: column(form, "date_column"),
    date_format: DATE_FORMATS.find((option) => option.value === format)?.value,
    payee_column: column(form, "payee_column"),
    memo_column: column(form, "memo_column"),
    amount_column: split ? null : column(form, "amount_column"),
    debit_column: split ? column(form, "debit_column") : null,
    credit_column: split ? column(form, "credit_column") : null,
    decimal_comma: form.get("decimal_comma") === "true",
    positive_is_spending: form.get("positive_is_spending") === "true"
  };
};

export const amountMode = (mapping: BankMapping): "single" | "split" =>
  !mapping.amount_column && (mapping.debit_column || mapping.credit_column) ? "split" : "single";

export const checkSummary = (check: BankCheck): string => {
  const parts = [`${plural(check.imported ?? 0, "new transaction", "new transactions")}`];
  if (check.categorised) parts.push(`${check.categorised} with a category from your history`);
  if (check.duplicates)
    parts.push(`${plural(check.duplicates, "row is", "rows are")} already in the account`);
  if (check.zero) parts.push(`${plural(check.zero, "row has", "rows have")} a zero amount`);
  return `${parts.join(", ")}.`;
};

const plural = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

export const resultMessage = (result: BankResult): string => {
  const parts = [`Imported ${plural(result.imported ?? 0, "transaction", "transactions")}`];
  if (result.categorised) parts.push(`${result.categorised} categorized from your history`);
  if (result.duplicates) parts.push(`skipped ${result.duplicates} already in the account`);
  if (result.zero) parts.push(`skipped ${plural(result.zero, "zero amount", "zero amounts")}`);
  return `${parts.join(", ")}.`;
};

export const uncategorisedNote = (imported: number, uncategorised: number): string => {
  if (uncategorised <= 0) return "Everything new already has a category.";
  if (uncategorised === imported) {
    return imported === 1
      ? "The new transaction has no category yet."
      : `None of the ${imported} new transactions has a category yet.`;
  }
  return `${uncategorised} of the ${imported} new transactions have no category yet.`;
};
