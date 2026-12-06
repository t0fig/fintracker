import * as client from "openid-client";
import type { Store } from "#lib/server/auth/store.ts";

export interface AppSession {
  accessToken: string;
  demoEndsAt?: number;
}

export interface StoredSession {
  accessToken: string;
  refreshToken: string;
  idToken: string;
  accessExpiresAt: number;
  demoEndsAt?: number;
  refreshing?: Promise<StoredSession | null>;
}

export interface PendingSignIn {
  codeVerifier: string;
  nonce: string;
  returnTo: string;
}

export interface AuthDependencies {
  getConfig: () => Promise<client.Configuration>;
  getDemoConfig?: () => Promise<client.Configuration>;
  sessions: Store<StoredSession>;
  pending: Store<PendingSignIn>;
  origin: string;
  now?: () => number;
}

export const CALLBACK_PATH = "/signin/callback";
export const SIGNIN_TTL_SECONDS = 10 * 60;
export const REFRESH_SKEW_MS = 30 * 1000;
// Keycloak's SSO idle timeout, used when a response omits refresh_expires_in.
const DEFAULT_SESSION_TTL_S = 30 * 60;
// Keycloak's access token lifespan, used when a response omits expires_in.
const DEFAULT_ACCESS_TTL_S = 5 * 60;

type TokenResponse = client.TokenEndpointResponse & client.TokenEndpointResponseHelpers;

const randomId = () =>
  Buffer.from(crypto.getRandomValues(new Uint8Array(32))).toString("base64url");

export const describeError = (error: unknown) =>
  error instanceof Error ? `${error.name}: ${error.message}` : "unknown error";

export const createAuth = ({
  getConfig,
  getDemoConfig,
  sessions,
  pending,
  origin,
  now = Date.now
}: AuthDependencies) => {
  const redirectUri = new URL(CALLBACK_PATH, origin).href;

  const demoConfig = () => {
    if (!getDemoConfig) throw new Error("The demo is not configured");
    return getDemoConfig();
  };

  const sessionTtlMs = (tokens: TokenResponse, demoEndsAt?: number) => {
    const seconds = tokens.refresh_expires_in;
    const ttl = (typeof seconds === "number" ? seconds : DEFAULT_SESSION_TTL_S) * 1000;
    return demoEndsAt === undefined ? ttl : Math.min(ttl, demoEndsAt - now());
  };

  const toStored = (tokens: TokenResponse, previous?: StoredSession): StoredSession => {
    const refreshToken = tokens.refresh_token ?? previous?.refreshToken;
    const idToken = tokens.id_token ?? previous?.idToken;
    if (!refreshToken || !idToken) throw new Error("Token response lacks a refresh or id token");
    return {
      accessToken: tokens.access_token,
      refreshToken,
      idToken,
      accessExpiresAt: now() + (tokens.expiresIn() ?? DEFAULT_ACCESS_TTL_S) * 1000,
      ...(previous?.demoEndsAt === undefined ? {} : { demoEndsAt: previous.demoEndsAt })
    };
  };

  const beginSignIn = async (returnTo = "/") => {
    const config = await getConfig();
    const codeVerifier = client.randomPKCECodeVerifier();
    const state = client.randomState();
    const nonce = client.randomNonce();
    pending.put(state, { codeVerifier, nonce, returnTo }, SIGNIN_TTL_SECONDS * 1000);
    const url = client.buildAuthorizationUrl(config, {
      redirect_uri: redirectUri,
      scope: "openid profile email",
      code_challenge: await client.calculatePKCECodeChallenge(codeVerifier),
      code_challenge_method: "S256",
      state,
      nonce
    });
    return { url, state };
  };

  const completeSignIn = async (callbackUrl: URL, cookieState: string | undefined) => {
    if (!cookieState) throw new Error("No sign-in in progress");
    const signIn = pending.take(cookieState);
    if (!signIn) throw new Error("Unknown or expired sign-in");
    // The library sends this URL minus its query as redirect_uri, so it is
    // rebuilt on the public origin rather than trusted from the request.
    const currentUrl = new URL(callbackUrl.pathname + callbackUrl.search, origin);
    const tokens = await client.authorizationCodeGrant(await getConfig(), currentUrl, {
      pkceCodeVerifier: signIn.codeVerifier,
      expectedState: cookieState,
      expectedNonce: signIn.nonce,
      idTokenExpected: true
    });
    const id = randomId();
    sessions.put(id, toStored(tokens), sessionTtlMs(tokens));
    return { id, returnTo: signIn.returnTo };
  };

  const refresh = (id: string, session: StoredSession) => {
    // Set before the first await, so concurrent requests share one refresh.
    session.refreshing ??= (async () => {
      try {
        const config = await (session.demoEndsAt === undefined ? getConfig() : demoConfig());
        const tokens = await client.refreshTokenGrant(config, session.refreshToken);
        // Signed out while refreshing: do not resurrect the session.
        if (sessions.get(id) !== session) return null;
        const next = toStored(tokens, session);
        sessions.put(id, next, sessionTtlMs(tokens, session.demoEndsAt));
        return next;
      } catch (error) {
        if (error instanceof client.ResponseBodyError) {
          console.error("Token refresh rejected, ending session:", describeError(error));
          sessions.delete(id);
          return null;
        }
        console.error("Token refresh failed, will retry:", describeError(error));
        session.refreshing = undefined;
        return session.accessExpiresAt > now() ? session : null;
      }
    })();
    return session.refreshing;
  };

  const resolveSession = async (id: string | undefined): Promise<AppSession | null> => {
    if (!id) return null;
    const session = sessions.get(id);
    if (!session) return null;
    const current =
      session.accessExpiresAt - now() > REFRESH_SKEW_MS ? session : await refresh(id, session);
    if (!current) return null;
    return current.demoEndsAt === undefined
      ? { accessToken: current.accessToken }
      : { accessToken: current.accessToken, demoEndsAt: current.demoEndsAt };
  };

  const startDemo = async (username: string, password: string, endsAt: number) => {
    const tokens = await client.genericGrantRequest(await demoConfig(), "password", {
      username,
      password,
      scope: "openid"
    });
    const id = randomId();
    const stored = { ...toStored(tokens), demoEndsAt: endsAt };
    sessions.put(id, stored, sessionTtlMs(tokens, endsAt));
    return { id, accessToken: stored.accessToken };
  };

  const endSession = async (id: string | undefined) => {
    const session = id ? sessions.take(id) : undefined;
    if (!session) return null;
    if (session.demoEndsAt !== undefined) {
      await revoke(session);
      return null;
    }
    return client.buildEndSessionUrl(await getConfig(), {
      id_token_hint: session.idToken,
      post_logout_redirect_uri: new URL("/", origin).href
    });
  };

  const revoke = async (session: StoredSession) => {
    try {
      await client.tokenRevocation(await demoConfig(), session.refreshToken, {
        token_type_hint: "refresh_token"
      });
    } catch (error) {
      console.error("Revoking the demo session failed:", describeError(error));
    }
  };

  return { beginSignIn, completeSignIn, resolveSession, endSession, startDemo };
};

export type Auth = ReturnType<typeof createAuth>;

// The demo client's own service-account token, which may only claim and free
// demo seats. Cached until shortly before it expires.
export const createBroker = (
  getDemoConfig: () => Promise<client.Configuration>,
  now: () => number = Date.now
) => {
  let cached: { token: string; expiresAt: number } | undefined;
  return async () => {
    if (cached && cached.expiresAt - now() > REFRESH_SKEW_MS) return cached.token;
    const tokens = await client.clientCredentialsGrant(await getDemoConfig());
    cached = {
      token: tokens.access_token,
      expiresAt: now() + (tokens.expiresIn() ?? DEFAULT_ACCESS_TTL_S) * 1000
    };
    return cached.token;
  };
};
