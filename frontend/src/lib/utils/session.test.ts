import { describe, expect, it } from "vitest";
import { getAccessToken, safeReturnPath } from "#lib/utils/session.ts";

const event = (session: { accessToken: string } | null, path = "/transactions?page=2") => ({
  locals: { session },
  url: new URL(`https://fintracker.test${path}`)
});

describe("getAccessToken", () => {
  it("returns the token of a session", () => {
    expect(getAccessToken(event({ accessToken: "token-1" }))).toBe("token-1");
  });

  it("redirects to the landing page with the requested path to return to", () => {
    let thrown: unknown;
    try {
      getAccessToken(event(null));
    } catch (error) {
      thrown = error;
    }

    expect(thrown).toMatchObject({
      status: 302,
      location: "/?returnTo=%2Ftransactions%3Fpage%3D2"
    });
  });
});

describe("safeReturnPath", () => {
  it("accepts a same-origin path", () => {
    expect(safeReturnPath("/transactions/modify/7")).toBe("/transactions/modify/7");
  });

  it("rejects anything that could leave the site", () => {
    for (const value of ["https://evil.test", "//evil.test", "/\\evil.test", "", undefined, 7]) {
      expect(safeReturnPath(value)).toBeUndefined();
    }
  });
});
