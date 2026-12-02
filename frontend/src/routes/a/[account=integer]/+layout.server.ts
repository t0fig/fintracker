import { error } from "@sveltejs/kit";
import type { LayoutServerLoad } from "./$types";
import { getAccessToken } from "#lib/utils/session.ts";

export const load: LayoutServerLoad = async (event) => {
  getAccessToken(event);
  const { accounts } = await event.parent();
  const activeAccount = accounts.find(({ id }) => id === Number(event.params.account));
  if (!activeAccount) error(404, "Not found");
  return { activeAccount };
};
