import { zfd } from "zod-form-data";
import { z } from "zod";

// Moved verbatim from the form actions, wording differences included. The
// amount rule is min(0) while its message says positive; see schemas.test.ts.

const name = (minMessage: string) =>
  zfd.text(z.string({ required_error: "Name is required!" }).min(1, { message: minMessage }));

const amount = (requiredError: string) =>
  zfd.numeric(
    z
      .number({ required_error: requiredError })
      .min(0, { message: "Amount must be a positive number!" })
  );

/** Account add and tag add. */
export const nameSchema = zfd.formData({
  name: name("Name must be at least 1 character long!")
});

export const renameAccountSchema = zfd.formData({
  id: zfd.numeric(
    z
      .number({ required_error: "Id is required!" })
      .min(1, { message: "Id must be a positive integer!" })
  ),
  name: name("Name must be at least 1 character long!")
});

export const addTransactionSchema = zfd.formData({
  name: name("Transaction name must be at least 1 character long!"),
  amount: amount("Amount is required")
});

export const modifyTransactionSchema = zfd.formData({
  name: name("Name must be at least 1 character long!"),
  amount: amount("Amount is required!")
});

/** Repetition add and modify. */
export const repetitionSchema = zfd.formData({
  name: name("Name must be at least 1 character long!"),
  amount: amount("Amount is required!"),
  frequencyValue: zfd.numeric(
    z
      .number({ required_error: "Frequency value is required!" })
      .min(1, { message: "Frequency value must be a positive number!" })
  ),
  endingCount: zfd.numeric(
    z.number().min(1, { message: "Ending count must be a positive number!" }).optional()
  )
});
