import type {
  EndingType,
  FrequencyType,
  Repetition,
  RepetitionRequest,
  Transaction,
  TransactionRequest
} from "#lib/api.ts";
import type { RepetitionInput, TransactionInput } from "#lib/utils/schemas.ts";

type TemplateInput = Omit<TransactionInput, "date">;

const template = (input: TemplateInput): TransactionRequest => ({
  payee: input.payee,
  amount: input.amount,
  type: input.type,
  category_id: input.category_id ?? null,
  tags: input.tags,
  memo: input.memo
});

export const buildTransaction = (input: TransactionInput): TransactionRequest => ({
  ...template(input),
  date: input.date
});

export const buildRepetition = (input: RepetitionInput): RepetitionRequest => ({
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
  ending_condition?: Partial<Repetition["ending_condition"]>;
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
  payee: text(values.payee),
  amount: number(values.amount),
  type: text(values.type) === "income" ? "income" : "expense",
  category_id: number(values.category_id) ?? null,
  tags: list(values.tags),
  memo: text(values.memo),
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
