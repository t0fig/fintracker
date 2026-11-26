import type { Category, EndingType, FrequencyType, Repetition, Transaction } from "#lib/api.ts";
import type { RepetitionInput, TransactionInput } from "#lib/utils/schemas.ts";

type TemplateInput = Omit<TransactionInput, "date">;

const template = (input: TemplateInput): Transaction => ({
  name: input.name,
  amount: input.amount,
  category: input.category,
  tags: input.tags,
  description: input.description
});

export const buildTransaction = (input: TransactionInput): Transaction => ({
  ...template(input),
  date: input.date
});

export const buildRepetition = (input: RepetitionInput): Repetition => ({
  start_date: input.startDate,
  frequency: { type: input.frequencyType, value: input.frequencyValue },
  ending_condition: {
    ending_type: input.endingType,
    ending_date: input.endingType === "date" ? input.endingDate : undefined,
    count: input.endingType === "count" ? input.endingCount : undefined
  },
  transaction: template(input)
});

export type TransactionDraft = Partial<Transaction>;
export type RepetitionDraft = {
  start_date?: string;
  frequency?: Partial<Repetition["frequency"]>;
  ending_condition?: Repetition["ending_condition"];
  transaction?: TransactionDraft;
};

type FormValues = Record<string, string | string[]>;
type Value = string | string[] | undefined;

const text = (value: Value) => (Array.isArray(value) ? value[0] : value) || undefined;
const list = (value: Value) => (value === undefined ? [] : Array.isArray(value) ? value : [value]);
const number = (value: Value) => {
  const parsed = Number(text(value));
  return text(value) !== undefined && Number.isFinite(parsed) ? parsed : undefined;
};
const oneOf = <T extends string>(value: Value, options: readonly T[]) =>
  options.find((option) => option === text(value));

export const transactionFromValues = (values: FormValues): TransactionDraft => ({
  name: text(values.name),
  amount: number(values.amount),
  category: (text(values.category) === "0" ? 0 : 1) satisfies Category,
  tags: list(values.tags),
  description: text(values.description),
  date: text(values.date)
});

export const repetitionFromValues = (values: FormValues): RepetitionDraft => ({
  start_date: text(values.startDate),
  frequency: {
    type: oneOf<FrequencyType>(values.frequencyType, ["daily", "weekly", "monthly", "yearly"]),
    value: number(values.frequencyValue)
  },
  ending_condition: {
    ending_type: oneOf<EndingType>(values.endingType, ["never", "count", "date"]),
    ending_date: text(values.endingDate),
    count: number(values.endingCount)
  },
  transaction: { ...transactionFromValues(values), date: undefined }
});
