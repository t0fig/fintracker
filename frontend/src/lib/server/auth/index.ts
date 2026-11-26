import * as client from "openid-client";
import {
  KEYCLOAK_CLIENT_ID,
  KEYCLOAK_CLIENT_SECRET,
  KEYCLOAK_ISSUER,
  ORIGIN
} from "$app/env/private";
import {
  createAuth,
  type Auth,
  type PendingSignIn,
  type StoredSession
} from "#lib/server/auth/oidc.ts";
import { createStore } from "#lib/server/auth/store.ts";

export {
  SESSION_COOKIE,
  SIGNIN_COOKIE,
  cookieOptions,
  clearOptions
} from "#lib/server/auth/cookies.ts";
export { SIGNIN_TTL_SECONDS, describeError, type AppSession } from "#lib/server/auth/oidc.ts";

const MAX_PENDING_SIGN_INS = 10_000;

export const keycloakOrigin = () => new URL(KEYCLOAK_ISSUER).origin;

let discovered: Promise<client.Configuration> | undefined;

// Cached on first use. A failure is dropped so the next request retries,
// because Keycloak can start after the frontend.
const getConfig = () => {
  discovered ??= client
    .discovery(
      new URL(KEYCLOAK_ISSUER),
      KEYCLOAK_CLIENT_ID,
      undefined,
      client.ClientSecretPost(KEYCLOAK_CLIENT_SECRET)
    )
    .catch((error: unknown) => {
      discovered = undefined;
      throw error;
    });
  return discovered;
};

let instance: Auth | undefined;

export const getAuth = () =>
  (instance ??= createAuth({
    getConfig,
    sessions: createStore<StoredSession>(),
    pending: createStore<PendingSignIn>({ maxEntries: MAX_PENDING_SIGN_INS }),
    origin: ORIGIN
  }));
