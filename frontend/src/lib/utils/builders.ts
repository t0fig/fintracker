import type { Repetition, Transaction } from "#lib/api.ts";
import { toWireDate } from "./dates";

type ParsedTransaction = { name: string; amount: number };
type ParsedRepetition = ParsedTransaction & { frequencyValue: number; endingCount?: number };

const transactionFields = (form: FormData, parsed: ParsedTransaction): Transaction => ({
  name: parsed.name,
  amount: parsed.amount,
  category: parseFloat(form.get("category")?.toString() || "1"),
  tags: form.getAll("tags").map((tag) => tag.toString()),
  description: form.get("description")?.toString()
});

/** The transaction add and modify forms. */
export const buildTransaction = (form: FormData, parsed: ParsedTransaction): Transaction => ({
  ...transactionFields(form, parsed),
  date: toWireDate(form.get("date")?.toString())
});

/** Cross-field checks the schema cannot express. Returns the first problem. */
export const validateRepetitionForm = (
  form: FormData,
  parsed: ParsedRepetition
): { message: string; field: string } | undefined => {
  if (form.get("endingType")?.toString() === "count" && !parsed.endingCount) {
    return {
      message: "With selected ending condition type you should provide a count!",
      field: "endingCount"
    };
  }
  if (form.get("endingType")?.toString() === "date" && !form.get("endingDate")?.toString()) {
    return {
      message: "With selected ending condition type you should provide an end date!",
      field: "endingDate"
    };
  }
  if (!form.get("startDate")?.toString()) {
    return { message: "You should provide a starting date!", field: "startDate" };
  }
  return undefined;
};

/** The repetition add and modify forms. Call after validateRepetitionForm. */
export const buildRepetition = (form: FormData, parsed: ParsedRepetition): Repetition => ({
  start_date: toWireDate(form.get("startDate")?.toString()),
  ending_condition: {
    ending_type: form.get("endingType")?.toString(),
    ending_date: toWireDate(form.get("endingDate")?.toString()),
    count: parsed.endingCount
  },
  transaction: transactionFields(form, parsed),
  frequency: {
    type: form.get("frequencyType")?.toString(),
    value: parsed.frequencyValue
  }
});
