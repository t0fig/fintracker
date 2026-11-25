import * as client from "openid-client";
import {
  KEYCLOAK_CLIENT_ID,
  KEYCLOAK_CLIENT_SECRET,
  KEYCLOAK_ISSUER,
  ORIGIN
} from "$app/env/private";
import { createAuth, type PendingSignIn, type StoredSession } from "./oidc";
import { createStore } from "./store";

export {
  SESSION_COOKIE,
  SIGNIN_COOKIE,
  SIGNIN_TTL_SECONDS,
  cookieOptions,
  clearOptions
} from "./cookies";
export { describeError, type AppSession } from "./oidc";

export const keycloakOrigin = () => new URL(KEYCLOAK_ISSUER).origin;

let discovered: Promise<client.Configuration> | undefined;

// Cached on first use. A failure is dropped so the next request retries,
// because compose does not start the frontend after Keycloak.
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

let instance: ReturnType<typeof createAuth> | undefined;

export const getAuth = () =>
  (instance ??= createAuth({
    getConfig,
    sessions: createStore<StoredSession>(),
    pending: createStore<PendingSignIn>(),
    origin: ORIGIN
  }));
