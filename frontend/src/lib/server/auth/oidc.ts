import * as client from "openid-client";
import type { Store } from "#lib/server/auth/store.ts";

/** What routes see. Tokens other than the access token never leave this module. */
export interface AppSession {
  accessToken: string;
}

export interface StoredSession {
  accessToken: string;
  refreshToken: string;
  idToken: string;
  accessExpiresAt: number;
  refreshing?: Promise<StoredSession | null>;
}

export interface PendingSignIn {
  codeVerifier: string;
  nonce: string;
  returnTo: string;
}

export interface AuthDependencies {
  getConfig: () => Promise<client.Configuration>;
  sessions: Store<StoredSession>;
  pending: Store<PendingSignIn>;
  /** Public origin, e.g. https://fintracker.com. Never taken from a request. */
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
  sessions,
  pending,
  origin,
  now = Date.now
}: AuthDependencies) => {
  const redirectUri = new URL(CALLBACK_PATH, origin).href;

  const sessionTtlMs = (tokens: TokenResponse) => {
    const seconds = tokens.refresh_expires_in;
    return (typeof seconds === "number" ? seconds : DEFAULT_SESSION_TTL_S) * 1000;
  };

  const toStored = (tokens: TokenResponse, previous?: StoredSession): StoredSession => {
    const refreshToken = tokens.refresh_token ?? previous?.refreshToken;
    const idToken = tokens.id_token ?? previous?.idToken;
    if (!refreshToken || !idToken) throw new Error("Token response lacks a refresh or id token");
    return {
      accessToken: tokens.access_token,
      refreshToken,
      idToken,
      accessExpiresAt: now() + (tokens.expiresIn() ?? DEFAULT_ACCESS_TTL_S) * 1000
    };
  };

  /** Returns the Keycloak URL to redirect to and the state to bind to the browser. */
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

  /**
   * Validates the callback and creates a session. Throws on any failure, and
   * creates nothing. `cookieState` is the state stored in the browser that
   * started the sign-in, which binds the callback to that browser.
   */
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
        const tokens = await client.refreshTokenGrant(await getConfig(), session.refreshToken);
        // Signed out while refreshing: do not resurrect the session.
        if (sessions.get(id) !== session) return null;
        const next = toStored(tokens, session);
        sessions.put(id, next, sessionTtlMs(tokens));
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

  /** The session for a cookie value, refreshed if needed, or null when signed out. */
  const resolveSession = async (id: string | undefined): Promise<AppSession | null> => {
    if (!id) return null;
    const session = sessions.get(id);
    if (!session) return null;
    const current =
      session.accessExpiresAt - now() > REFRESH_SKEW_MS ? session : await refresh(id, session);
    return current ? { accessToken: current.accessToken } : null;
  };

  /** Removes the session and returns the Keycloak logout URL, or null if there was none. */
  const endSession = async (id: string | undefined) => {
    const session = id ? sessions.take(id) : undefined;
    if (!session) return null;
    return client.buildEndSessionUrl(await getConfig(), {
      id_token_hint: session.idToken,
      post_logout_redirect_uri: new URL("/", origin).href
    });
  };

  return { beginSignIn, completeSignIn, resolveSession, endSession };
};

export type Auth = ReturnType<typeof createAuth>;
