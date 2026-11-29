import { zfd } from "zod-form-data";
import { z } from "zod";
import { MAX_TEXT } from "#lib/api.ts";
import { CATEGORY_COLORS } from "#lib/utils/categories.ts";

const MAX_AMOUNT = 1e17;
const MAX_ICON = 16;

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

const currency = zfd.text(
  z
    .string()
    .trim()
    .toUpperCase()
    .regex(/^[A-Z]{3}$/, { error: "Currency must be a 3-letter code like USD!" })
    .optional()
);

export const accountSchema = zfd.formData({ name: name("Name"), currency });

export const renameAccountSchema = zfd.formData({
  id: zfd.numeric(z.number().int().positive()),
  name: name("Name"),
  currency
});

export const categorySchema = zfd.formData({
  name: name("Name"),
  group: name("Group"),
  kind: zfd.text(z.enum(["income", "expense", "transfer"], { error: "Please choose a kind!" })),
  color: zfd.text(z.enum(CATEGORY_COLORS, { error: "Please choose a colour!" })),
  icon: zfd.text(
    z
      .string({ error: "Icon is required!" })
      .trim()
      .min(1, { error: "Icon is required!" })
      .max(MAX_ICON, { error: "Icon must be one emoji!" })
  )
});

const transactionFields = {
  payee: name("Payee"),
  amount: zfd.numeric(
    z
      .number({ error: "Amount is required!" })
      .positive({ error: "Amount must be greater than 0!" })
      .lt(MAX_AMOUNT, { error: "Amount is too large!" })
  ),
  type: zfd.text(
    z.enum(["income", "expense"], { error: "Please choose a type!" }).default("expense")
  ),
  category_id: zfd.numeric(z.number().int().positive().optional()),
  tags: zfd.repeatableOfType(
    zfd.text(
      z.string().max(MAX_TEXT, { error: `Tag names must be at most ${MAX_TEXT} characters!` })
    )
  ),
  memo: zfd.text(
    z
      .string()
      .max(MAX_TEXT, { error: `Memo must be at most ${MAX_TEXT} characters!` })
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

export const categoriseSchema = zfd.formData({
  ids: zfd
    .repeatableOfType(zfd.numeric(z.number().int().positive()))
    .pipe(
      z
        .array(z.number())
        .min(1, { error: "Choose at least one transaction!" })
        .max(500, { error: "At most 500 transactions can be changed at once!" })
    ),
  category_id: zfd.text(
    z
      .union([z.literal("none"), z.string().regex(/^[1-9]\d*$/)], {
        error: "Please choose a category!"
      })
      .transform((value) => (value === "none" ? null : Number(value)))
  )
});

export const similarSchema = zfd.formData({
  id: zfd.numeric(z.number().int().positive())
});
