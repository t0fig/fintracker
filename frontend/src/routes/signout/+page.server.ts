import { signOut } from "../../auth";
import type { Actions } from "./$types";
import { env } from "$env/dynamic/private";
import { redirect } from "@sveltejs/kit";

export const actions = {
  default: async (event) => {
    const session = await event.locals.auth();
    if (!session) {
      throw redirect(302, "/");
    }
    if (session.id_token) {
      await logoutKeycloak(session.id_token);
    }
    return signOut(event);
  }
} satisfies Actions;

async function logoutKeycloak(idToken: string) {
  await fetch(`${env.KEYCLOAK_ISSUER}/protocol/openid-connect/logout`, {
    method: "POST",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded"
    },
    body: new URLSearchParams({
      id_token_hint: idToken
    })
  });
}
