import * as client from "openid-client";
import {
  DEMO_USER_PASSWORD,
  KEYCLOAK_CLIENT_ID,
  KEYCLOAK_CLIENT_SECRET,
  KEYCLOAK_DEMO_CLIENT_ID,
  KEYCLOAK_DEMO_CLIENT_SECRET,
  KEYCLOAK_ISSUER,
  ORIGIN
} from "$app/env/private";
import {
  createAuth,
  createBroker,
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

export const demoEnabled = () =>
  Boolean(KEYCLOAK_DEMO_CLIENT_ID && KEYCLOAK_DEMO_CLIENT_SECRET && DEMO_USER_PASSWORD);

export const demoPassword = () => DEMO_USER_PASSWORD;

// Cached on first use. A failure is dropped so the next request retries,
// because Keycloak can start after the frontend.
const discover = (clientId: () => string, secret: () => string) => {
  let discovered: Promise<client.Configuration> | undefined;
  return () => {
    discovered ??= client
      .discovery(new URL(KEYCLOAK_ISSUER), clientId(), undefined, client.ClientSecretPost(secret()))
      .catch((error: unknown) => {
        discovered = undefined;
        throw error;
      });
    return discovered;
  };
};

const getConfig = discover(
  () => KEYCLOAK_CLIENT_ID,
  () => KEYCLOAK_CLIENT_SECRET
);
const getDemoConfig = discover(
  () => KEYCLOAK_DEMO_CLIENT_ID,
  () => KEYCLOAK_DEMO_CLIENT_SECRET
);

let instance: Auth | undefined;

export const getAuth = () =>
  (instance ??= createAuth({
    getConfig,
    getDemoConfig: demoEnabled() ? getDemoConfig : undefined,
    sessions: createStore<StoredSession>(),
    pending: createStore<PendingSignIn>({ maxEntries: MAX_PENDING_SIGN_INS }),
    origin: ORIGIN
  }));

export const brokerToken = createBroker(getDemoConfig);
