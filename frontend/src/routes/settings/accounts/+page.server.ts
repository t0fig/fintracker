import type { Actions, PageServerLoad } from "./$types";
import { accountSchema, renameAccountSchema } from "#lib/utils/schemas.ts";
import { getAccessToken } from "#lib/utils/session.ts";
import { invalid, loadOrFail, submit } from "#lib/utils/actions.ts";
import {
  addAccount,
  getAccounts,
  removeAccount,
  renameAccount,
  switchAccount
} from "#lib/utils/accountRequests.ts";
import { getBalance, getIncome, getSpending } from "#lib/utils/transactionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => {
    const [accounts, income, expense, balance] = await Promise.all([
      getAccounts(accessToken),
      getIncome(accessToken),
      getSpending(accessToken),
      getBalance(accessToken)
    ]);
    return { accounts, income, expense, balance };
  });
};

export const actions = {
  add: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = accountSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    return submit(
      form,
      () => addAccount(result.data.name, result.data.currency, accessToken),
      "Account added."
    );
  },
  switch: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    return submit(
      form,
      () => switchAccount(Number(form.get("id")), accessToken),
      "Switched account."
    );
  },
  rename: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    const result = renameAccountSchema.safeParse(form);
    if (!result.success) return invalid(form, result.error.issues);
    return submit(
      form,
      () => renameAccount(result.data.id, result.data.name, result.data.currency, accessToken),
      "Account saved."
    );
  },
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    return submit(
      form,
      () => removeAccount(String(form.get("id")), accessToken),
      "Account deleted."
    );
  }
} satisfies Actions;
