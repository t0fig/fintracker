import * as client from "openid-client";
import { env } from "$env/dynamic/private";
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

const required = (name: string) => {
  const value = env[name];
  if (!value) throw new Error(`${name} is not set`);
  return value;
};

let discovered: Promise<client.Configuration> | undefined;

// Cached on first use. A failure is dropped so the next request retries,
// because compose does not start the frontend after Keycloak.
const getConfig = () => {
  discovered ??= client
    .discovery(
      new URL(required("KEYCLOAK_ISSUER")),
      required("KEYCLOAK_CLIENT_ID"),
      undefined,
      client.ClientSecretPost(required("KEYCLOAK_CLIENT_SECRET"))
    )
    .catch((error: unknown) => {
      discovered = undefined;
      throw error;
    });
  return discovered;
};

let instance: ReturnType<typeof createAuth> | undefined;

// Created on first request, not at import, so the build never reads runtime env.
export const getAuth = () =>
  (instance ??= createAuth({
    getConfig,
    sessions: createStore<StoredSession>(),
    pending: createStore<PendingSignIn>(),
    origin: required("ORIGIN")
  }));
