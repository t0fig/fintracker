import { zfd } from "zod-form-data";
import { z } from "zod";
import { MAX_TEXT } from "#lib/api.ts";
import { CATEGORY_COLORS, DEFAULT_GROUP, DEFAULT_ICON } from "#lib/utils/categories.ts";
import { MAX_LIMIT } from "#lib/utils/filters.ts";

export const MAX_AMOUNT = 1e9;
const MAX_ICON = 16;
const CURRENCIES = new Set(Intl.supportedValuesOf("currency"));

const article = (label: string) => (/^[aeiou]/i.test(label) ? "an" : "a");
const required = (label: string) => `Enter ${article(label)} ${label.toLowerCase()}.`;
const tooLong = (label: string) => `${label} can be at most ${MAX_TEXT} characters.`;

export const parseAmount = (input: string): number | { error: string } => {
  let text = input.trim().replace(/^\$\s*/, "");
  if (/^\d{1,3}(,\d{3})+(\.\d*)?$/.test(text)) text = text.replaceAll(",", "");
  if (text.includes(",")) return { error: "Use a point for cents, like 12.50." };
  if (!/^(\d+\.?\d*|\.\d+)$/.test(text)) return { error: "Enter an amount, like 12.50." };
  if ((text.split(".")[1] ?? "").length > 2) return { error: "Use at most 2 decimal places." };
  const amount = Number(text);
  if (amount <= 0) return { error: "Amount must be more than 0." };
  if (amount >= MAX_AMOUNT) return { error: "Amount must be under 1,000,000,000." };
  return amount;
};

const date = (label: string) =>
  zfd.text(
    z.iso.date({
      error: (issue) =>
        issue.input === undefined ? required(label) : `${label} must be a valid date.`
    })
  );

const name = (label: string) =>
  zfd.text(
    z
      .string({ error: required(label) })
      .trim()
      .min(1, { error: required(label) })
      .max(MAX_TEXT, { error: tooLong(label) })
  );

export const nameSchema = zfd.formData({ name: name("Name") });

const currency = zfd.text(
  z
    .string()
    .trim()
    .toUpperCase()
    .refine((code) => CURRENCIES.has(code), { error: "Choose a currency from the list." })
    .optional()
);

export const accountSchema = zfd.formData({ name: name("Name"), currency });

export const categorySchema = zfd
  .formData({
    name: name("Name"),
    group: zfd.text(
      z
        .string()
        .trim()
        .max(MAX_TEXT, { error: tooLong("Group") })
        .default("")
        .transform((group) => group || DEFAULT_GROUP)
    ),
    kind: zfd.text(
      z.enum(["income", "expense", "transfer"], { error: "Choose what it counts as." })
    ),
    color: zfd.text(z.enum(CATEGORY_COLORS, { error: "Choose a color." })),
    icon: zfd.text(
      z
        .string()
        .trim()
        .max(MAX_ICON, { error: "Use one emoji for the icon." })
        .default("")
        .transform((icon) => icon || DEFAULT_ICON)
    ),
    monthly_limit: zfd.text(
      z
        .string()
        .optional()
        .transform((value, context) => {
          if (value === undefined || value.trim() === "") return null;
          const parsed = parseAmount(value);
          if (typeof parsed === "number") return parsed;
          context.addIssue({ code: "custom", message: parsed.error });
          return z.NEVER;
        })
    )
  })
  .transform((category) => ({
    ...category,
    monthly_limit: category.kind === "expense" ? category.monthly_limit : null
  }));

const amount = zfd.text(
  z.string({ error: "Enter an amount." }).transform((value, context) => {
    const parsed = parseAmount(value);
    if (typeof parsed === "number") return parsed;
    context.addIssue({ code: "custom", message: parsed.error });
    return z.NEVER;
  })
);

const transactionFields = {
  payee: name("Name"),
  amount,
  type: zfd.text(
    z.enum(["income", "expense"], { error: "Choose Spending or Income." }).default("expense")
  ),
  category_id: zfd.numeric(z.number().int().positive().optional()),
  tags: zfd.repeatable(
    z
      .array(z.string())
      .transform((tags) =>
        tags
          .flatMap((tag) => tag.split(","))
          .map((tag) => tag.trim())
          .filter(Boolean)
      )
      .pipe(z.array(z.string().max(MAX_TEXT, { error: tooLong("Tags") })))
  ),
  memo: zfd.text(
    z
      .string()
      .max(MAX_TEXT, { error: tooLong("Note") })
      .default("")
  )
};

export const transactionSchema = zfd.formData({
  ...transactionFields,
  date: date("Date")
});

const wholeNumber = (missing: string, max: number) =>
  z
    .number({ error: missing })
    .int({ error: "Use a whole number." })
    .min(1, { error: "Use 1 or more." })
    .max(max, { error: `Use ${max} or less.` });

export const repetitionSchema = zfd
  .formData({
    ...transactionFields,
    startDate: date("Starting date"),
    frequencyType: zfd.text(
      z.enum(["daily", "weekly", "monthly", "yearly"], {
        error: "Choose days, weeks, months or years."
      })
    ),
    frequencyValue: zfd.numeric(wholeNumber("Enter how often it repeats.", 1000)),
    endingType: zfd.text(z.enum(["never", "count", "date"], { error: "Choose when it ends." })),
    endingCount: zfd.numeric(wholeNumber("Enter the number of times.", 10000).optional()),
    endingDate: zfd.text(z.iso.date({ error: "End date must be a valid date." }).optional())
  })
  .superRefine((value, context) => {
    if (value.endingType === "count" && value.endingCount === undefined) {
      context.addIssue({
        code: "custom",
        path: ["endingCount"],
        message: "Enter the number of times."
      });
    }
    if (value.endingType === "date") {
      if (!value.endingDate) {
        context.addIssue({ code: "custom", path: ["endingDate"], message: "Enter an end date." });
      } else if (value.endingDate < value.startDate) {
        context.addIssue({
          code: "custom",
          path: ["endingDate"],
          message: "The end date is before the starting date."
        });
      }
    }
  });

export type TransactionInput = z.infer<typeof transactionSchema>;
export type RepetitionInput = z.infer<typeof repetitionSchema>;

export const categoriseSchema = zfd.formData({
  ids: zfd.repeatableOfType(zfd.numeric(z.number().int().positive())).pipe(
    z
      .array(z.number())
      .min(1, { error: "Choose at least one transaction." })
      .max(MAX_LIMIT, { error: `Change at most ${MAX_LIMIT} transactions at once.` })
  ),
  category_id: zfd.text(
    z
      .union([z.literal("none"), z.string().regex(/^[1-9]\d*$/)], {
        error: "Choose a category."
      })
      .transform((value) => (value === "none" ? null : Number(value)))
  )
});

export const similarSchema = zfd.formData({
  id: zfd.numeric(z.number().int().positive())
});
