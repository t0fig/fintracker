import type { Actions, PageServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";
import { loadOrFail, submit } from "#lib/utils/actions.ts";
import { getRepetitions, removeRepetition } from "#lib/utils/repetitionRequests.ts";

export const load: PageServerLoad = async (event) => {
  const accessToken = getAccessToken(event);
  return loadOrFail(async () => ({ repetitions: await getRepetitions(accessToken) }));
};

export const actions = {
  remove: async (event) => {
    const accessToken = getAccessToken(event);
    const form = await event.request.formData();
    return submit(
      form,
      () => removeRepetition(String(form.get("id")), accessToken),
      "Scheduled transaction deleted."
    );
  }
} satisfies Actions;
