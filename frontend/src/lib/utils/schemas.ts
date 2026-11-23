import { zfd } from "zod-form-data";
import { z } from "zod";

const name = (minMessage: string) =>
  zfd.text(z.string({ error: "Name is required!" }).min(1, { error: minMessage }));

const amount = (requiredError: string) =>
  zfd.numeric(
    z.number({ error: requiredError }).positive({ error: "Amount must be a positive number!" })
  );

/** Account add and tag add. */
export const nameSchema = zfd.formData({
  name: name("Name must be at least 1 character long!")
});

export const renameAccountSchema = zfd.formData({
  id: zfd.numeric(
    z.number({ error: "Id is required!" }).min(1, { error: "Id must be a positive integer!" })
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
      .number({ error: "Frequency value is required!" })
      .min(1, { error: "Frequency value must be a positive number!" })
  ),
  endingCount: zfd.numeric(
    z.number().min(1, { error: "Ending count must be a positive number!" }).optional()
  )
});
