import { beforeEach, describe, expect, it, vi } from "vitest";
import * as client from "openid-client";
import {
  createAuth,
  createBroker,
  type Auth,
  type PendingSignIn,
  type StoredSession
} from "#lib/server/auth/oidc.ts";
import { createStore, type Store } from "#lib/server/auth/store.ts";

vi.mock("openid-client", () => ({
  randomPKCECodeVerifier: vi.fn(() => "verifier-1"),
  calculatePKCECodeChallenge: vi.fn(async () => "challenge-1"),
  randomState: vi.fn(() => "state-1"),
  randomNonce: vi.fn(() => "nonce-1"),
  buildAuthorizationUrl: vi.fn(
    (_config: unknown, params: Record<string, string>) =>
      new URL(`https://idp.test/authorize?${new URLSearchParams(params)}`)
  ),
  authorizationCodeGrant: vi.fn(),
  refreshTokenGrant: vi.fn(),
  genericGrantRequest: vi.fn(),
  clientCredentialsGrant: vi.fn(),
  tokenRevocation: vi.fn(async () => undefined),
  buildEndSessionUrl: vi.fn(
    (_config: unknown, params: Record<string, string>) =>
      new URL(`https://idp.test/logout?${new URLSearchParams(params)}`)
  ),
  ResponseBodyError: class ResponseBodyError extends Error {}
}));

type TokenResponse = Awaited<ReturnType<typeof client.refreshTokenGrant>>;

const ORIGIN = "https://fintracker.test";
const config = {} as client.Configuration;
const demoConfig = { demo: true } as unknown as client.Configuration;

// `never` fits both grants' return types, which differ only in a decryption marker.
const tokens = (overrides: Record<string, unknown> = {}, expiresIn = 300) =>
  ({
    access_token: "access-1",
    refresh_token: "refresh-1",
    id_token: "id-1",
    token_type: "bearer",
    refresh_expires_in: 1800,
    ...overrides,
    expiresIn: () => expiresIn,
    claims: () => undefined
  }) as never;

const callback = (state = "state-1") =>
  new URL(`http://frontend:3000/signin/callback?code=code-1&state=${state}`);

describe("createAuth", () => {
  let time: number;
  let sessions: Store<StoredSession>;
  let pending: Store<PendingSignIn>;
  let auth: Auth;
  const grant = vi.mocked(client.authorizationCodeGrant);
  const refreshGrant = vi.mocked(client.refreshTokenGrant);

  beforeEach(() => {
    vi.clearAllMocks();
    // clearAllMocks keeps queued Once values, which would leak between tests.
    grant.mockReset();
    refreshGrant.mockReset();
    vi.spyOn(console, "error").mockImplementation(() => {});
    time = 1_000_000;
    const now = () => time;
    sessions = createStore<StoredSession>({ now });
    pending = createStore<PendingSignIn>({ now });
    auth = createAuth({
      getConfig: async () => config,
      getDemoConfig: async () => demoConfig,
      sessions,
      pending,
      origin: ORIGIN,
      now
    });
  });

  const signIn = async (response = tokens()) => {
    await auth.beginSignIn();
    grant.mockResolvedValueOnce(response);
    return auth.completeSignIn(callback(), "state-1");
  };

  describe("beginSignIn", () => {
    it("requests the code flow with PKCE S256, state and nonce on the public origin", async () => {
      const { url, state } = await auth.beginSignIn();

      expect(state).toBe("state-1");
      expect(Object.fromEntries(url.searchParams)).toEqual({
        redirect_uri: `${ORIGIN}/signin/callback`,
        scope: "openid profile email",
        code_challenge: "challenge-1",
        code_challenge_method: "S256",
        state: "state-1",
        nonce: "nonce-1"
      });
      expect(client.calculatePKCECodeChallenge).toHaveBeenCalledWith("verifier-1");
    });
  });

  describe("completeSignIn", () => {
    it("creates no session without a sign-in cookie", async () => {
      await auth.beginSignIn();

      await expect(auth.completeSignIn(callback(), undefined)).rejects.toThrow();
      expect(grant).not.toHaveBeenCalled();
      expect(sessions.size).toBe(0);
    });

    it("creates no session for a state it did not issue", async () => {
      await auth.beginSignIn();

      await expect(auth.completeSignIn(callback("forged"), "forged")).rejects.toThrow();
      expect(grant).not.toHaveBeenCalled();
      expect(sessions.size).toBe(0);
    });

    it("creates no session once the sign-in has expired", async () => {
      await auth.beginSignIn();
      time += 10 * 60 * 1000;

      await expect(auth.completeSignIn(callback(), "state-1")).rejects.toThrow();
      expect(grant).not.toHaveBeenCalled();
    });

    it("accepts a callback only once", async () => {
      await signIn();
      grant.mockResolvedValueOnce(tokens());

      await expect(auth.completeSignIn(callback(), "state-1")).rejects.toThrow();
      expect(grant).toHaveBeenCalledTimes(1);
      expect(sessions.size).toBe(1);
    });

    it("creates no session when the grant fails validation", async () => {
      await auth.beginSignIn();
      grant.mockRejectedValueOnce(new Error("unexpected ID Token nonce claim value"));

      await expect(auth.completeSignIn(callback(), "state-1")).rejects.toThrow("nonce");
      expect(sessions.size).toBe(0);
    });

    it("validates against the public origin with every check", async () => {
      await signIn();

      const [, currentUrl, checks] = grant.mock.calls[0];
      expect((currentUrl as URL).href).toBe(`${ORIGIN}/signin/callback?code=code-1&state=state-1`);
      expect(checks).toEqual({
        pkceCodeVerifier: "verifier-1",
        expectedState: "state-1",
        expectedNonce: "nonce-1",
        idTokenExpected: true
      });
    });

    it("creates a session that lives as long as the refresh token", async () => {
      const { id } = await signIn();

      expect(id).toMatch(/^[\w-]{43}$/);
      time += 1800 * 1000 - 1;
      expect(sessions.get(id)).toBeDefined();
      time += 1;
      expect(sessions.get(id)).toBeUndefined();
    });

    it("returns to the path the sign-in started from, defaulting to the landing page", async () => {
      await auth.beginSignIn("/transactions/modify/7");
      grant.mockResolvedValueOnce(tokens());
      await expect(auth.completeSignIn(callback(), "state-1")).resolves.toMatchObject({
        returnTo: "/transactions/modify/7"
      });

      await expect(signIn()).resolves.toMatchObject({ returnTo: "/" });
    });
  });

  describe("resolveSession", () => {
    it("is null without a session", async () => {
      await expect(auth.resolveSession(undefined)).resolves.toBeNull();
      await expect(auth.resolveSession("unknown")).resolves.toBeNull();
    });

    it("does not refresh a token with more than 30 seconds left", async () => {
      const { id } = await signIn();
      time += (300 - 31) * 1000;

      await expect(auth.resolveSession(id)).resolves.toEqual({ accessToken: "access-1" });
      expect(refreshGrant).not.toHaveBeenCalled();
    });

    it("refreshes a token with 30 seconds or less left", async () => {
      const { id } = await signIn();
      time += (300 - 30) * 1000;
      refreshGrant.mockResolvedValueOnce(tokens({ access_token: "access-2" }));

      await expect(auth.resolveSession(id)).resolves.toEqual({ accessToken: "access-2" });
      expect(refreshGrant).toHaveBeenCalledWith(config, "refresh-1");
    });

    it("refreshes once for concurrent requests", async () => {
      const { id } = await signIn();
      time += 300 * 1000;
      refreshGrant.mockResolvedValueOnce(tokens({ access_token: "access-2" }));

      const results = await Promise.all([auth.resolveSession(id), auth.resolveSession(id)]);

      expect(results).toEqual([{ accessToken: "access-2" }, { accessToken: "access-2" }]);
      expect(refreshGrant).toHaveBeenCalledTimes(1);
    });

    it("keeps the previous refresh and id tokens when a refresh omits them", async () => {
      const { id } = await signIn();
      time += 300 * 1000;
      refreshGrant.mockResolvedValueOnce(
        tokens({ access_token: "access-2", refresh_token: undefined, id_token: undefined })
      );
      await auth.resolveSession(id);
      time += 300 * 1000;
      refreshGrant.mockResolvedValueOnce(tokens({ access_token: "access-3" }));

      await expect(auth.resolveSession(id)).resolves.toEqual({ accessToken: "access-3" });
      expect(refreshGrant).toHaveBeenCalledTimes(2);
      expect(refreshGrant).toHaveBeenLastCalledWith(config, "refresh-1");
    });

    it("ends the session when Keycloak rejects the refresh", async () => {
      const { id } = await signIn();
      time += 300 * 1000;
      refreshGrant.mockRejectedValueOnce(
        Object.assign(Object.create(client.ResponseBodyError.prototype), {
          message: "invalid_grant"
        })
      );

      await expect(auth.resolveSession(id)).resolves.toBeNull();
      await expect(auth.resolveSession(id)).resolves.toBeNull();
      expect(refreshGrant).toHaveBeenCalledTimes(1);
      expect(sessions.size).toBe(0);
    });

    it("keeps the session when Keycloak is unreachable, so a later request retries", async () => {
      const { id } = await signIn();
      time += (300 - 10) * 1000;
      refreshGrant.mockRejectedValueOnce(new TypeError("fetch failed"));
      refreshGrant.mockResolvedValueOnce(tokens({ access_token: "access-2" }));

      await expect(auth.resolveSession(id)).resolves.toEqual({ accessToken: "access-1" });
      await expect(auth.resolveSession(id)).resolves.toEqual({ accessToken: "access-2" });
      expect(refreshGrant).toHaveBeenCalledTimes(2);
    });

    it("does not resurrect a session signed out during its refresh", async () => {
      const { id } = await signIn();
      time += 300 * 1000;
      let finish!: (value: TokenResponse) => void;
      refreshGrant.mockReturnValueOnce(new Promise((resolve) => (finish = resolve)));

      const resolving = auth.resolveSession(id);
      await auth.endSession(id);
      finish(tokens({ access_token: "access-2" }));

      await expect(resolving).resolves.toBeNull();
      expect(sessions.size).toBe(0);
    });
  });

  describe("endSession", () => {
    it("is null without a session", async () => {
      await expect(auth.endSession(undefined)).resolves.toBeNull();
      await expect(auth.endSession("unknown")).resolves.toBeNull();
    });

    it("removes the session and returns the Keycloak logout URL", async () => {
      const { id } = await signIn();

      const url = await auth.endSession(id);

      expect(Object.fromEntries(url!.searchParams)).toEqual({
        id_token_hint: "id-1",
        post_logout_redirect_uri: `${ORIGIN}/`
      });
      await expect(auth.resolveSession(id)).resolves.toBeNull();
    });
  });

  describe("demo sessions", () => {
    const passwordGrant = vi.mocked(client.genericGrantRequest);
    const revocation = vi.mocked(client.tokenRevocation);

    const startDemo = (leaseMs = 10 * 60 * 1000) => {
      passwordGrant.mockResolvedValueOnce(tokens());
      return auth.startDemo("demo-01", "seat-password", time + leaseMs);
    };

    it("signs the seat in with the password grant on the demo client", async () => {
      const { accessToken } = await startDemo();

      expect(accessToken).toBe("access-1");
      expect(passwordGrant).toHaveBeenCalledWith(demoConfig, "password", {
        username: "demo-01",
        password: "seat-password",
        scope: "openid"
      });
    });

    it("ends with the lease even though the refresh token lasts longer", async () => {
      const endsAt = time + 10 * 60 * 1000;
      const { id } = await startDemo();
      await expect(auth.resolveSession(id)).resolves.toEqual({
        accessToken: "access-1",
        demoEndsAt: endsAt
      });

      time = endsAt;

      expect(sessions.get(id)).toBeUndefined();
    });

    it("refreshes with the demo client and keeps the lease's end", async () => {
      const { id } = await startDemo();
      time += 300 * 1000;
      refreshGrant.mockResolvedValueOnce(tokens({ access_token: "access-2" }));

      await expect(auth.resolveSession(id)).resolves.toMatchObject({ accessToken: "access-2" });
      expect(refreshGrant).toHaveBeenCalledWith(demoConfig, "refresh-1");
      time += 5 * 60 * 1000;
      expect(sessions.get(id)).toBeUndefined();
    });

    it("revokes the refresh token on sign-out instead of sending the browser to Keycloak", async () => {
      const { id } = await startDemo();

      await expect(auth.endSession(id)).resolves.toBeNull();

      expect(revocation).toHaveBeenCalledWith(demoConfig, "refresh-1", {
        token_type_hint: "refresh_token"
      });
      expect(client.buildEndSessionUrl).not.toHaveBeenCalled();
      expect(sessions.size).toBe(0);
    });

    it("creates no session when the seat's password is refused", async () => {
      passwordGrant.mockRejectedValueOnce(new Error("invalid_grant"));

      await expect(auth.startDemo("demo-01", "wrong", time + 1000)).rejects.toThrow();
      expect(sessions.size).toBe(0);
    });
  });

  describe("createBroker", () => {
    it("reuses the service-account token until 30 seconds before it expires", async () => {
      const credentialsGrant = vi.mocked(client.clientCredentialsGrant);
      credentialsGrant.mockResolvedValueOnce(tokens({ access_token: "broker-1" }));
      credentialsGrant.mockResolvedValueOnce(tokens({ access_token: "broker-2" }));
      const broker = createBroker(
        async () => demoConfig,
        () => time
      );

      await expect(broker()).resolves.toBe("broker-1");
      time += (300 - 31) * 1000;
      await expect(broker()).resolves.toBe("broker-1");
      time += 1000;
      await expect(broker()).resolves.toBe("broker-2");
      expect(credentialsGrant).toHaveBeenCalledWith(demoConfig);
    });
  });
});
