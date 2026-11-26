import { zfd } from "zod-form-data";
import { z } from "zod";
import { MAX_TEXT } from "#lib/api.ts";

const MAX_AMOUNT = 1e17;

const date = (label: string) =>
  zfd.text(
    z.iso.date({
      error: (issue) =>
        issue.input === undefined ? `${label} is required!` : `${label} must be a valid date!`
    })
  );

const name = (label: string) =>
  zfd.text(
    z
      .string({ error: `${label} is required!` })
      .trim()
      .min(1, { error: `${label} is required!` })
      .max(MAX_TEXT, { error: `${label} must be at most ${MAX_TEXT} characters!` })
  );

export const nameSchema = zfd.formData({ name: name("Name") });

export const renameAccountSchema = zfd.formData({
  id: zfd.numeric(z.number().int().positive()),
  name: name("Name")
});

const transactionFields = {
  name: name("Name"),
  amount: zfd.numeric(
    z
      .number({ error: "Amount is required!" })
      .positive({ error: "Amount must be greater than 0!" })
      .lt(MAX_AMOUNT, { error: "Amount is too large!" })
  ),
  category: zfd.numeric(
    z.union([z.literal(0), z.literal(1)], { error: "Please choose a category!" }).default(1)
  ),
  tags: zfd.repeatableOfType(
    zfd.text(
      z.string().max(MAX_TEXT, { error: `Tag names must be at most ${MAX_TEXT} characters!` })
    )
  ),
  description: zfd.text(
    z
      .string()
      .max(MAX_TEXT, { error: `Description must be at most ${MAX_TEXT} characters!` })
      .default("")
  )
};

export const transactionSchema = zfd.formData({
  ...transactionFields,
  date: date("Date")
});

export const repetitionSchema = zfd
  .formData({
    ...transactionFields,
    startDate: date("Starting date"),
    frequencyType: zfd.text(
      z.enum(["daily", "weekly", "monthly", "yearly"], { error: "Please choose a unit!" })
    ),
    frequencyValue: zfd.numeric(
      z
        .number({ error: "Interval is required!" })
        .int({ error: "Interval must be a whole number!" })
        .min(1, { error: "Interval must be at least 1!" })
        .max(1000, { error: "Interval must be at most 1000!" })
    ),
    endingType: zfd.text(
      z.enum(["never", "count", "date"], { error: "Please choose when it ends!" })
    ),
    endingCount: zfd.numeric(
      z
        .number()
        .int({ error: "Count must be a whole number!" })
        .min(1, { error: "Count must be at least 1!" })
        .max(10000, { error: "Count must be at most 10000!" })
        .optional()
    ),
    endingDate: zfd.text(z.iso.date({ error: "End date must be a valid date!" }).optional())
  })
  .superRefine((value, context) => {
    if (value.endingType === "count" && value.endingCount === undefined) {
      context.addIssue({ code: "custom", path: ["endingCount"], message: "Count is required!" });
    }
    if (value.endingType === "date") {
      if (!value.endingDate) {
        context.addIssue({
          code: "custom",
          path: ["endingDate"],
          message: "End date is required!"
        });
      } else if (value.endingDate < value.startDate) {
        context.addIssue({
          code: "custom",
          path: ["endingDate"],
          message: "End date must not be before the starting date!"
        });
      }
    }
  });

export type TransactionInput = z.infer<typeof transactionSchema>;
export type RepetitionInput = z.infer<typeof repetitionSchema>;
